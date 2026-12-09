/*
 * Copyright (c) Live2D Inc. All rights reserved.
 *
 * The motion, blink, and breath update order follows Cubism Java Samples 5-r.5
 * (LAppModel / LAppMinimumModel) under the Live2D Open Software License:
 * https://www.live2d.com/eula/live2d-open-software-license-agreement_en.html
 */
package io.github.tavantuan24.asalife.live2d;

import android.app.ActivityManager;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.util.Log;

import com.live2d.sdk.cubism.framework.CubismDefaultParameterId.ParameterId;
import com.live2d.sdk.cubism.framework.CubismFramework;
import com.live2d.sdk.cubism.framework.CubismModelSettingJson;
import com.live2d.sdk.cubism.framework.ICubismModelSetting;
import com.live2d.sdk.cubism.framework.effect.CubismBreath;
import com.live2d.sdk.cubism.framework.effect.CubismEyeBlink;
import com.live2d.sdk.cubism.framework.effect.CubismLook;
import com.live2d.sdk.cubism.framework.id.CubismId;
import com.live2d.sdk.cubism.framework.math.CubismMatrix44;
import com.live2d.sdk.cubism.framework.model.CubismUserModel;
import com.live2d.sdk.cubism.framework.motion.CubismBreathUpdater;
import com.live2d.sdk.cubism.framework.motion.CubismEyeBlinkUpdater;
import com.live2d.sdk.cubism.framework.motion.CubismExpressionMotion;
import com.live2d.sdk.cubism.framework.motion.CubismExpressionUpdater;
import com.live2d.sdk.cubism.framework.motion.CubismLookUpdater;
import com.live2d.sdk.cubism.framework.motion.CubismMotion;
import com.live2d.sdk.cubism.framework.motion.CubismPhysicsUpdater;
import com.live2d.sdk.cubism.framework.motion.CubismPoseUpdater;
import com.live2d.sdk.cubism.framework.motion.IBooleanSupplier;
import com.live2d.sdk.cubism.framework.rendering.CubismRenderer;
import com.live2d.sdk.cubism.framework.rendering.android.CubismOffscreenManagerAndroid;
import com.live2d.sdk.cubism.framework.rendering.android.CubismRendererAndroid;

import io.github.tavantuan24.asalife.tts.MouthShape;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One Cubism model: idle motion, eye blink, breath, expressions, lip sync while Asa speaks, and a random
 * reaction motion on tap.
 * GL calls stay on the GL thread. A load failure is thrown so Home can draw
 * the sprite instead.
 */
public final class AsaLive2DModel extends CubismUserModel {
    public static final int WALLPAPER_BACKGROUND_COLOR = 0xff17192b;
    static final int PRIORITY_IDLE = 1;
    static final int PRIORITY_NORMAL = 2;
    private static final int PRIORITY_FORCE = 3;
    private static final String GROUP_IDLE = "Idle";
    private static final String GROUP_TAP = "TapBody";
    private static final String GROUP_WAVE = "Wave";

    private static final int MAX_TEXTURE_SAMPLE = 4;

    private final AssetManager assets;
    private final String modelJsonPath;
    private final String modelDirectory;
    /** Ceiling on the final ParamMouthOpenY: motion, expression and voice blended together. */
    private final float mouthMax;
    private final int textureSampleSize;
    private final boolean wallpaper;
    private ICubismModelSetting modelSetting;
    private String lastTapGroup;
    /** 0-95 while loading on the GL thread; the first frame on screen is the last 5 (the view reports it). */
    private volatile int loadProgress;
    private final Map<String, CubismMotion> motions = new HashMap<String, CubismMotion>();
    private final Map<String, CubismExpressionMotion> expressions = new HashMap<String, CubismExpressionMotion>();
    /** Set from any thread, started on the GL thread at the next motion update. */
    private final AtomicReference<String> pendingExpression = new AtomicReference<String>();
    /** Reaction motion group, same timing as the expression; "" cancels one not yet started. */
    private final AtomicReference<String> pendingReactionMotion = new AtomicReference<String>();
    private final List<CubismId> eyeBlinkIds = new ArrayList<CubismId>();
    private final List<CubismId> lipSyncIds = new ArrayList<CubismId>();
    private final List<Integer> textureIds = new ArrayList<Integer>();
    private final CubismMatrix44 projection = CubismMatrix44.create();
    private boolean motionUpdated;
    private boolean loaded;
    private boolean released;
    private int viewWidth;
    private int viewHeight;
    private volatile boolean motionAllowed = true;

    public static int sampleSizeFor(Context context) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        // Bitmap pixels live outside the Java heap since API 26, so the heap size says nothing about room for
        // the 2048 atlas; halving it on 192 MB-heap phones made Asa blurry on most devices.
        boolean lowRam = manager != null && manager.isLowRamDevice();
        return lowRam ? 2 : 1;
    }

    public AsaLive2DModel(AssetManager assets, String modelJsonPath, int textureSampleSize, boolean wallpaper) {
        this.assets = assets;
        this.modelJsonPath = modelJsonPath;
        this.textureSampleSize = textureSampleSize < 1 ? 1 : textureSampleSize;
        this.wallpaper = wallpaper;
        int slash = modelJsonPath.lastIndexOf('/');
        this.modelDirectory = slash < 0 ? "" : modelJsonPath.substring(0, slash + 1);
        this.mouthMax = modelDirectory.contains("live2d/asa") ? MouthShape.ASA_MAX_OPEN : 1f;
    }

    public void setMotionAllowed(boolean allowed) {
        motionAllowed = allowed;
    }

    public void onSurfaceCreated() {
        if (released) {
            return;
        }
        // Shader programs and offscreen targets are process-wide and belong to
        // the EGL context that created them. Leaving Home (Settings, or Live2D
        // off) destroys that context. Reusing the singletons clears the view
        // and never throws, so the room stays empty.
        prepareGlContext();
        if (!loaded) {
            loadAssets();
            loaded = true;
            return;
        }
        if (viewWidth > 0 && viewHeight > 0) {
            reloadRenderer();
        } else {
            deleteRenderer();
            deleteTextures();
        }
    }

    public void onSurfaceChanged(int width, int height) {
        if (released || width <= 0 || height <= 0) {
            return;
        }
        viewWidth = width;
        viewHeight = height;
        setRenderTargetSize(width, height);
        if (loaded && getRenderer() == null) {
            reloadRenderer();
        }
    }

    public void onDrawFrame(boolean advanceMotion) {
        if (released) {
            return;
        }
        if (model == null || getRenderer() == null || viewWidth <= 0 || viewHeight <= 0) {
            if (loaded && model != null && getRenderer() == null && viewWidth > 0 && viewHeight > 0) {
                throw new IllegalStateException("Live2D renderer was not created");
            }
            return;
        }
        GLES20.glViewport(0, 0, viewWidth, viewHeight);
        // The wallpaper host paints Asa's room before this call, so only the TextureView clears.
        if (!wallpaper) {
            // Alpha 0 lets the room show through the TextureView.
            GLES20.glClearColor(0f, 0f, 0f, 0f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        }

        CubismOffscreenManagerAndroid.getInstance().beginFrameProcess();
        if (motionAllowed && advanceMotion) {
            updateMotion(deltaSeconds);
        }
        draw(buildProjection());
        CubismOffscreenManagerAndroid.getInstance().endFrameProcess();
        CubismOffscreenManagerAndroid.getInstance().releaseStaleRenderTextures();
    }

    public static void clearWallpaperBackground() {
        GLES20.glClearColor(
            Color.red(WALLPAPER_BACKGROUND_COLOR) / 255f,
            Color.green(WALLPAPER_BACKGROUND_COLOR) / 255f,
            Color.blue(WALLPAPER_BACKGROUND_COLOR) / 255f,
            1f
        );
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
    }

    private float deltaSeconds;

    public void setDeltaSeconds(float deltaSeconds) {
        this.deltaSeconds = deltaSeconds;
    }

    public void playTap() {
        if (released || model == null || modelSetting == null) {
            return;
        }
        List<String> present = new ArrayList<String>();
        for (String group : TapMotionPicker.GROUPS) {
            if (modelSetting.getMotionCount(group) > 0) {
                present.add(group);
            }
        }
        String group = TapMotionPicker.pick(present, lastTapGroup);
        if (group == null) {
            group = GROUP_TAP;
        }
        // A tap during another reaction is refused (-1) and does not count as the last one.
        if (modelSetting.getMotionCount(group) > 0 && startMotion(group, 0, PRIORITY_NORMAL) >= 0) {
            lastTapGroup = group;
        }
    }

    public void playWave() {
        if (released || model == null || modelSetting == null) {
            return;
        }
        if (modelSetting.getMotionCount(GROUP_WAVE) > 0) {
            startMotion(GROUP_WAVE, 0, PRIORITY_NORMAL);
        }
    }

    /**
     * Fades to the expression named in model3.json (neutral, smile, happy, shy, think, sad, surprised).
     * Safe from any thread; an unknown name is ignored.
     */
    public void setExpression(String name) {
        pendingExpression.set(name);
    }

    /**
     * A chat reply's emotion: the expression, held until the next one, and one play of the motion group,
     * which interrupts a tap or an older reaction. A null group starts no motion. Safe from any thread.
     */
    public void playReaction(String expression, String motionGroup) {
        pendingReactionMotion.set(motionGroup == null ? "" : motionGroup);
        pendingExpression.set(expression);
    }

    /** True while a reaction such as the wave plays; idle motions do not count. */
    public boolean isReacting() {
        return !released && motionManager.getCurrentPriority() >= PRIORITY_NORMAL;
    }

    public void release() {
        if (released) {
            return;
        }
        released = true;
        deleteTextures();
        delete();
    }

    public int getLoadProgress() {
        return loadProgress;
    }

    private void markLoaded(int percent) {
        loadProgress = Math.max(loadProgress, percent);
    }

    private void loadAssets() {
        markLoaded(5);
        byte[] settingBytes = readBytes(modelJsonPath);
        CubismModelSettingJson setting = new CubismModelSettingJson(settingBytes);
        if (setting.getJson() == null) {
            throw new IllegalStateException("Could not read " + modelJsonPath);
        }
        modelSetting = setting;

        String moc = setting.getModelFileName();
        if (moc == null || moc.isEmpty()) {
            throw new IllegalStateException("Model json has no moc");
        }
        loadModel(readBytes(resolve(moc)), true);
        if (model == null) {
            throw new IllegalStateException("Moc failed to load");
        }
        markLoaded(30);

        String pose = setting.getPoseFileName();
        if (pose != null && !pose.isEmpty()) {
            loadPose(readBytes(resolve(pose)));
        }
        if (this.pose != null) {
            updateScheduler.addUpdatableList(new CubismPoseUpdater(this.pose));
        }

        if (setting.getEyeBlinkParameterCount() > 0) {
            eyeBlink = CubismEyeBlink.create(setting);
            updateScheduler.addUpdatableList(new CubismEyeBlinkUpdater(new IBooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return motionUpdated;
                }
            }, eyeBlink));
        }

        breath = CubismBreath.create();
        List<CubismBreath.BreathParameterData> breathParameters = new ArrayList<CubismBreath.BreathParameterData>();
        breathParameters.add(new CubismBreath.BreathParameterData(id(ParameterId.ANGLE_X), 0.0f, 15.0f, 6.5345f, 0.5f));
        breathParameters.add(new CubismBreath.BreathParameterData(id(ParameterId.ANGLE_Y), 0.0f, 8.0f, 3.5345f, 0.5f));
        breathParameters.add(new CubismBreath.BreathParameterData(id(ParameterId.ANGLE_Z), 0.0f, 10.0f, 5.5345f, 0.5f));
        breathParameters.add(new CubismBreath.BreathParameterData(id(ParameterId.BODY_ANGLE_X), 0.0f, 4.0f, 15.5345f, 0.5f));
        breathParameters.add(new CubismBreath.BreathParameterData(id(ParameterId.BREATH), 0.5f, 0.5f, 3.2345f, 0.5f));
        breath.setParameters(breathParameters);
        updateScheduler.addUpdatableList(new CubismBreathUpdater(breath));

        String physics = setting.getPhysicsFileName();
        if (physics != null && !physics.isEmpty()) {
            loadPhysics(readBytes(resolve(physics)));
        }
        if (this.physics != null) {
            updateScheduler.addUpdatableList(new CubismPhysicsUpdater(this.physics));
        }
        markLoaded(45);

        CubismLook look = CubismLook.create();
        List<CubismLook.LookParameterData> lookParameters = new ArrayList<CubismLook.LookParameterData>();
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.ANGLE_X), 30.0f));
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.ANGLE_Y), 0.0f, 30.0f));
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.ANGLE_Z), 0.0f, 0.0f, -30.0f));
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.BODY_ANGLE_X), 10.0f));
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.EYE_BALL_X), 1.0f));
        lookParameters.add(new CubismLook.LookParameterData(id(ParameterId.EYE_BALL_Y), 0.0f, 1.0f));
        look.setParameters(lookParameters);
        this.look = look;
        updateScheduler.addUpdatableList(new CubismLookUpdater(look, dragManager));

        for (int i = 0; i < setting.getEyeBlinkParameterCount(); i++) {
            eyeBlinkIds.add(setting.getEyeBlinkParameterId(i));
        }
        for (int i = 0; i < setting.getLipSyncParameterCount(); i++) {
            lipSyncIds.add(setting.getLipSyncParameterId(i));
        }
        for (int i = 0; i < setting.getExpressionCount(); i++) {
            CubismExpressionMotion expression = loadExpression(readBytes(resolve(setting.getExpressionFileName(i))));
            if (expression == null) {
                throw new IllegalStateException("Expression failed to load: " + setting.getExpressionName(i));
            }
            expressions.put(setting.getExpressionName(i), expression);
        }
        if (!expressions.isEmpty()) {
            updateScheduler.addUpdatableList(new CubismExpressionUpdater(expressionManager));
        }
        if (!lipSyncIds.isEmpty()) {
            updateScheduler.addUpdatableList(new SpeechMouthUpdater(lipSyncIds, mouthMax));
        }
        updateScheduler.sortUpdatableList();

        Map<String, Float> layout = new HashMap<String, Float>();
        if (setting.getLayoutMap(layout)) {
            modelMatrix.setupFromLayout(layout);
        }
        model.saveParameters();

        int groups = setting.getMotionGroupCount();
        for (int i = 0; i < groups; i++) {
            preloadGroup(setting.getMotionGroupName(i));
            markLoaded(45 + 40 * (i + 1) / groups);
        }
        motionManager.stopAllMotions();
        markLoaded(85);
    }

    private void preloadGroup(String group) {
        int count = modelSetting.getMotionCount(group);
        for (int i = 0; i < count; i++) {
            String relative = modelSetting.getMotionFileName(group, i);
            if (relative == null || relative.isEmpty()) {
                continue;
            }
            CubismMotion motion = loadMotion(readBytes(resolve(relative)), true);
            if (motion == null) {
                continue;
            }
            float fadeIn = modelSetting.getMotionFadeInTimeValue(group, i);
            if (fadeIn >= 0f) {
                motion.setFadeInTime(fadeIn);
            }
            float fadeOut = modelSetting.getMotionFadeOutTimeValue(group, i);
            if (fadeOut >= 0f) {
                motion.setFadeOutTime(fadeOut);
            }
            motion.setEffectIds(eyeBlinkIds, lipSyncIds);
            motions.put(group + "_" + i, motion);
        }
    }

    private void prepareGlContext() {
        Log.i("Live2D", "Rebuilding Cubism GL resources for this context");
        CubismRendererAndroid.reloadShader();
        CubismOffscreenManagerAndroid.releaseInstance();
        for (int i = 0; i < 8; i++) {
            if (GLES20.glGetError() == GLES20.GL_NO_ERROR) {
                break;
            }
        }
    }

    private void reloadRenderer() {
        deleteRenderer();
        deleteTextures();
        CubismRenderer renderer = CubismRendererAndroid.create(viewWidth, viewHeight);
        setupRenderer(renderer);
        checkGl("renderer setup"); // Cubism allocates its mask buffers here
        markLoaded(88);
        setupTextures();
        markLoaded(95);
    }

    private void setupTextures() {
        CubismRendererAndroid renderer = getRenderer();
        if (renderer == null || modelSetting == null) {
            return;
        }
        for (int index = 0; index < modelSetting.getTextureCount(); index++) {
            String relative = modelSetting.getTextureFileName(index);
            if (relative == null || relative.isEmpty()) {
                continue;
            }
            byte[] encoded = readBytes(resolve(relative));
            int textureId = uploadTexture(relative, encoded);
            textureIds.add(textureId);
            renderer.bindTexture(index, textureId);
            renderer.isPremultipliedAlpha(true);
        }
    }

    /**
     * Uploads one atlas. An atlas larger than GL_MAX_TEXTURE_SIZE is halved before upload, down to
     * MAX_TEXTURE_SAMPLE. Any GL error throws instead of retrying (GlOutOfMemoryException for
     * GL_OUT_OF_MEMORY, after which the context state is undefined), and the caller falls back to the sprite.
     */
    private int uploadTexture(String relative, byte[] encoded) {
        int[] maxSize = new int[1];
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxSize, 0);
        checkGl("GL_MAX_TEXTURE_SIZE query"); // also surfaces any error left pending, never drops it
        for (int sample = textureSampleSize; ; sample *= 2) {
            Bitmap bitmap = decodeTexture(relative, encoded, sample);
            try {
                if (maxSize[0] > 0 && Math.max(bitmap.getWidth(), bitmap.getHeight()) > maxSize[0]) {
                    if (sample >= MAX_TEXTURE_SAMPLE) {
                        throw new IllegalStateException(relative + " exceeds GL_MAX_TEXTURE_SIZE " + maxSize[0]);
                    }
                    continue;
                }
                int[] ids = new int[1];
                GLES20.glGenTextures(1, ids, 0);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0]);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
                checkUpload(ids, relative, "texImage2D");
                GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
                checkUpload(ids, relative, "glGenerateMipmap");
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER,
                        GLES20.GL_LINEAR_MIPMAP_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
                checkUpload(ids, relative, "texture filters");
                return ids[0];
            } finally {
                bitmap.recycle();
            }
        }
    }

    private static void checkUpload(int[] ids, String relative, String step) {
        int error = pendingGlError();
        if (error != GLES20.GL_NO_ERROR) {
            GLES20.glDeleteTextures(1, ids, 0);
            throw glFailure(error, step + " for " + relative);
        }
    }

    private static void checkGl(String step) {
        int error = pendingGlError();
        if (error != GLES20.GL_NO_ERROR) {
            throw glFailure(error, step);
        }
    }

    /**
     * Reads every pending GL error flag (a driver may report them in any order) and returns
     * GL_OUT_OF_MEMORY if any was set, otherwise the first error, or GL_NO_ERROR.
     */
    private static int pendingGlError() {
        int first = GLES20.GL_NO_ERROR;
        for (int i = 0; i < 16; i++) { // GLES 2.0 has six error flags; the bound only guards a broken driver
            int error = GLES20.glGetError();
            if (error == GLES20.GL_NO_ERROR) {
                break;
            }
            if (first == GLES20.GL_NO_ERROR || error == GLES20.GL_OUT_OF_MEMORY) {
                first = error;
            }
        }
        return first;
    }

    /** For other GL uploads on the same context (the wallpaper room): only running out of memory is fatal. */
    public static void throwIfOutOfMemory(String step) {
        if (pendingGlError() == GLES20.GL_OUT_OF_MEMORY) {
            throw glFailure(GLES20.GL_OUT_OF_MEMORY, step);
        }
    }

    private static IllegalStateException glFailure(int error, String step) {
        String message = step + " failed (GL error 0x" + Integer.toHexString(error) + ")";
        return error == GLES20.GL_OUT_OF_MEMORY ? new GlOutOfMemoryException(message) : new IllegalStateException(message);
    }

    /**
     * The GPU ran out of memory. The GL context's state is undefined afterwards, so the host must not load
     * another model on it (the wallpaper drops to its still frame).
     */
    public static final class GlOutOfMemoryException extends IllegalStateException {
        GlOutOfMemoryException(String message) {
            super(message);
        }
    }

    private Bitmap decodeTexture(String relative, byte[] encoded, int sampleSize) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPremultiplied = true;
        options.inSampleSize = sampleSize;
        while (true) {
            try {
                Bitmap bitmap = BitmapFactory.decodeByteArray(encoded, 0, encoded.length, options);
                if (bitmap != null) {
                    return bitmap;
                }
            } catch (OutOfMemoryError error) {
                if (options.inSampleSize >= MAX_TEXTURE_SAMPLE) {
                    throw error;
                }
            }
            if (options.inSampleSize >= MAX_TEXTURE_SAMPLE) {
                throw new IllegalStateException("Could not decode " + relative);
            }
            options.inSampleSize = Math.max(2, options.inSampleSize * 2);
        }
    }

    private void updateMotion(float delta) {
        isUpdated(false);
        motionUpdated = false;
        String next = pendingExpression.getAndSet(null);
        if (next != null) {
            CubismExpressionMotion expression = expressions.get(next);
            if (expression != null) {
                expressionManager.startMotionPriority(expression, PRIORITY_FORCE);
            } else {
                Log.w("Live2D", "No expression named " + next);
            }
        }
        String reaction = pendingReactionMotion.getAndSet(null);
        if (reaction != null && !reaction.isEmpty() && modelSetting.getMotionCount(reaction) > 0) {
            startMotion(reaction, 0, PRIORITY_FORCE);
        }
        model.loadParameters();
        if (motionManager.isFinished()) {
            if (modelSetting.getMotionCount(GROUP_IDLE) > 0) {
                startMotion(GROUP_IDLE, 0, PRIORITY_IDLE);
            }
        } else {
            motionUpdated = motionManager.updateMotion(model, delta);
        }
        model.saveParameters();
        updateScheduler.onLateUpdate(model, delta);
        // Expressions add on top of the motion and the voice blends in during handover, so cap the sum.
        for (CubismId mouth : lipSyncIds) {
            if (model.getParameterValue(mouth) > mouthMax) {
                model.setParameterValue(mouth, mouthMax);
            }
        }
        model.update();
        isUpdated(true);
    }

    private int startMotion(String group, int number, int priority) {
        if (priority == 3) {
            motionManager.setReservationPriority(priority);
        } else if (!motionManager.reserveMotion(priority)) {
            return -1;
        }
        CubismMotion motion = motions.get(group + "_" + number);
        if (motion == null) {
            return -1;
        }
        return motionManager.startMotionPriority(motion, priority);
    }

    private void draw(CubismMatrix44 matrix) {
        CubismMatrix44.multiply(modelMatrix.getArray(), matrix.getArray(), matrix.getArray());
        CubismRendererAndroid renderer = getRenderer();
        renderer.setMvpMatrix(matrix);
        renderer.drawModel();
    }

    private CubismMatrix44 buildProjection() {
        projection.loadIdentity();
        float aspect = (float) viewWidth / (float) viewHeight;
        float displayRatio = (float) viewHeight / (float) viewWidth;
        float canvasRatio = model.getCanvasHeight() / model.getCanvasWidth();
        if (canvasRatio < displayRatio) {
            getModelMatrix().setWidth(2.0f);
            projection.scale(1.0f, aspect);
        } else {
            getModelMatrix().setHeight(2.0f);
            projection.scale(1.0f / aspect, 1.0f);
        }
        if (wallpaper) {
            // About 58% of the screen tall, feet on the room's floor above the unlock hint.
            projection.translateY(-0.23f);
        }
        return projection;
    }

    private void deleteTextures() {
        if (textureIds.isEmpty()) {
            return;
        }
        int[] ids = new int[textureIds.size()];
        for (int i = 0; i < textureIds.size(); i++) {
            ids[i] = textureIds.get(i);
        }
        GLES20.glDeleteTextures(ids.length, ids, 0);
        textureIds.clear();
    }

    private CubismId id(ParameterId parameter) {
        return CubismFramework.getIdManager().getId(parameter.getId());
    }

    private String resolve(String relative) {
        if (relative.indexOf('\\') >= 0 || relative.startsWith("/") || relative.contains("..")) {
            throw new IllegalArgumentException("unsafe Live2D path: " + relative);
        }
        return modelDirectory + relative;
    }

    private byte[] readBytes(String path) {
        try (InputStream stream = assets.open(path)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) >= 0) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (IOException error) {
            throw new IllegalStateException("Missing Live2D asset " + path, error);
        }
    }
}
