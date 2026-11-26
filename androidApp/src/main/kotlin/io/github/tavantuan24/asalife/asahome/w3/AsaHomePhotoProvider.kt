package io.github.tavantuan24.asalife.asahome.w3

import androidx.core.content.FileProvider

/** Wave 3: own FileProvider subclass so it never clashes with Godot's `androidx.core.content.FileProvider` entry. */
class AsaHomePhotoProvider : FileProvider()
