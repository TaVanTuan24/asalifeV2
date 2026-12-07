# Cài đặt máy ảo Grok cho issue agent, từng bước

Làm một lần. Xong thì chạy phần **Kiểm thử chấp nhận** ở cuối [`issue-agent.md`](issue-agent.md).
Mỗi bước có dòng **✅ Kiểm tra**: chưa đạt thì đừng sang bước sau.

Ký hiệu trong lệnh:
- `<user-grok>`: user Linux mà Grok chạy lệnh (bước 0 cho biết).
- `<bot-login>`: tên tài khoản bot GitHub (bước 1).

Phần làm trên **web GitHub** là bước 1–2. Phần làm trên **máy ảo** là bước 0, 3–9: nhờ Grok chạy từng khối lệnh,
hoặc tự mở terminal của máy ảo nếu Grok cho phép.

---

## Bước 0. Xem máy ảo có gì

```bash
cat /etc/os-release | head -3; whoami; sudo -n true && echo "SUDO OK"
nproc; free -h | head -2; df -h ~ | tail -1
```

✅ Kiểm tra:
- Ubuntu/Debian (lệnh cài bên dưới dùng `apt`). Distro khác thì đổi lệnh cài gói tương ứng.
- Có dòng `SUDO OK`. **Không có sudo thì dừng lại:** không tạo được user `coder`, nghĩa là Claude/Codex sẽ đọc được token bot.
  Hỏi xem Grok có cách cấp quyền root không, trước khi đi tiếp.
- Đủ chỗ cho `verify.sh`: nên có từ 4 nhân, 8 GB RAM, 20 GB ổ trống. Ít hơn thì bỏ bước 7, để CI kiểm tra.
- Ghi lại kết quả `whoami`: đó là `<user-grok>`.

## Bước 1. Tài khoản bot GitHub (trên web)

1. Đăng xuất GitHub (hoặc mở cửa sổ ẩn danh), tạo tài khoản mới, ví dụ `asalife-bot`. Bật xác thực 2 bước.
2. Bằng tài khoản **của bạn**: repo `asalifeV2` › Settings › Collaborators › Add people › `<bot-login>`, quyền **Write**.
3. Bằng tài khoản **bot**: mở email mời, bấm Accept.
4. Vẫn bằng tài khoản bot: Settings › Developer settings › Personal access tokens › **Tokens (classic)** › Generate new token (classic):
   - Note: `asalife issue agent`; Expiration: 90 ngày (ghi lịch nhắc gia hạn).
   - Chỉ tick **`repo`**. **Không tick `workflow`**, không tick gì khác.
   - Generate, copy token (bắt đầu bằng `ghp_`). Chỉ hiện một lần.

✅ Kiểm tra: trang Collaborators của repo hiện `<bot-login>` với quyền Write, không còn chữ "Pending".

## Bước 2. Bảo vệ nhánh `main` (trên web, tài khoản của bạn)

Repo › Settings › Rules › Rulesets › New ruleset › New branch ruleset:

1. Ruleset name: `main`; Enforcement status: **Active**.
2. Target branches › Add target › Include default branch.
3. Bypass list › Add bypass › **Repository admin** (chỉ mục này).
4. Tick:
   - **Restrict deletions**
   - **Require a pull request before merging** › Required approvals: **1**
   - **Require status checks to pass** › Add checks › `verify`
   - **Block force pushes**
5. Create.

✅ Kiểm tra: mở một PR bất kỳ của bạn, nút merge báo cần 1 approval, và có ô "Merge without waiting for requirements (bypass rules)".
Từ giờ PR của chính bạn merge bằng ô đó hoặc `gh pr merge <số> --merge --admin`.

## Bước 3. Cài gói hệ thống (máy ảo)

```bash
sudo apt-get update
sudo apt-get install -y git curl unzip jq openjdk-21-jdk-headless ca-certificates gnupg

# GitHub CLI (kho chính thức của GitHub)
sudo mkdir -p -m 755 /etc/apt/keyrings
curl -fsSL https://cli.github.com/packages/githubcli-archive-keyring.gpg \
  | sudo tee /etc/apt/keyrings/githubcli-archive-keyring.gpg > /dev/null
sudo chmod go+r /etc/apt/keyrings/githubcli-archive-keyring.gpg
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/githubcli-archive-keyring.gpg] https://cli.github.com/packages stable main" \
  | sudo tee /etc/apt/sources.list.d/github-cli.list > /dev/null

# Node.js 22 (cho Claude Code / Codex)
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -

sudo apt-get update && sudo apt-get install -y gh nodejs
```

✅ Kiểm tra: `git --version; gh --version; java -version; node --version` đều chạy; `java` báo 21, `node` báo v22.

## Bước 4. User `coder`, nhóm `agent`, quyền sudo hẹp (máy ảo)

```bash
G=$(whoami)                                   # <user-grok>
sudo useradd -m -s /bin/bash coder
sudo groupadd -f agent
sudo usermod -aG agent "$G"
sudo usermod -aG agent coder
chmod 700 ~                                   # coder không đọc được nhà của Grok
echo "$G ALL=(coder) NOPASSWD: ALL" | sudo tee /etc/sudoers.d/issue-agent > /dev/null
sudo chmod 440 /etc/sudoers.d/issue-agent
sudo visudo -c
echo 'umask 002' >> ~/.profile                # file Grok tạo, coder sửa được
echo 'umask 002' | sudo tee -a /home/coder/.profile > /dev/null   # file coder tạo, Grok sửa/xoá được
```

Đăng xuất rồi vào lại phiên của `<user-grok>` (hoặc `newgrp agent`) để nhóm mới có hiệu lực.

✅ Kiểm tra:
- `id` có `agent`.
- `sudo -n -u coder whoami` in ra `coder`, không hỏi mật khẩu.
- `sudo -u coder ls ~` (nhà của Grok) báo **Permission denied**.
- `sudo visudo -c` báo `parsed OK`.

## Bước 5. Đăng nhập GitHub bằng token bot (máy ảo, user Grok)

Dán token vào file bằng trình soạn thảo, không gõ vào lệnh (để không lưu lại trong lịch sử shell):

```bash
nano ~/bot-token.txt                          # dán token ghp_..., lưu, thoát
gh auth login --with-token < ~/bot-token.txt && shred -u ~/bot-token.txt
gh auth setup-git
chmod 700 ~/.config/gh
gh api user --jq .login                       # phải ra <bot-login>, không phải tên bạn
```

✅ Kiểm tra:
- `gh auth status` báo đăng nhập bằng `<bot-login>`; dòng Token scopes chỉ có `repo`.
- `ls ~/bot-token.txt` báo không có file.
- `sudo -u coder gh auth status` báo **chưa đăng nhập**.

## Bước 6. Repo dùng chung `/srv/asalifeV2` (máy ảo, user Grok)

```bash
sudo mkdir -p /srv/asalifeV2
sudo chown "$(whoami)":agent /srv/asalifeV2
sudo chmod 2775 /srv/asalifeV2
gh repo clone TaVanTuan24/asalifeV2 /srv/asalifeV2
cd /srv/asalifeV2
git config core.sharedRepository group
chmod -R g+rwX /srv/asalifeV2
git config user.name "asalife-issue-agent"
git config user.email "$(gh api user --jq '"\(.id)+\(.login)@users.noreply.github.com"')"
sudo -u coder -H git config --global --add safe.directory /srv/asalifeV2
```

✅ Kiểm tra:
- `git -C /srv/asalifeV2 config user.email` ra dạng `12345678+<bot-login>@users.noreply.github.com`.
- `sudo -u coder -H git -C /srv/asalifeV2 status` chạy được, không báo "dubious ownership".
- `sudo -u coder -H touch /srv/asalifeV2/.coder-test && rm /srv/asalifeV2/.coder-test` chạy được: coder ghi được, Grok xoá được.
- `sudo -u coder -H env GIT_TERMINAL_PROMPT=0 git -C /srv/asalifeV2 push --dry-run origin HEAD:refs/heads/coder-test` **thất bại** (coder không có quyền push).

## Bước 7. JDK và Android SDK cho `verify.sh` (máy ảo, user coder)

Bỏ qua bước này nếu bước 0 cho thấy máy yếu; agent sẽ ghi "không chạy được verify" vào PR và CI kiểm tra thay.

Lấy link **Command line tools only › Linux** mới nhất ở <https://developer.android.com/studio#command-line-tools-only>, rồi:

```bash
sudo -iu coder
mkdir -p ~/android-sdk/cmdline-tools && cd ~/android-sdk/cmdline-tools
curl -fLo tools.zip "<link commandlinetools-linux-..._latest.zip>"
unzip -q tools.zip && rm tools.zip && mv cmdline-tools latest
cat >> ~/.profile <<'EOF'
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/android-sdk
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH
EOF
source ~/.profile
yes | sdkmanager --licenses > /dev/null
sdkmanager --install "platforms;android-37.0" "build-tools;37.0.0" "platform-tools"
exit
```

Máy ARM thì `JAVA_HOME` là `/usr/lib/jvm/java-21-openjdk-arm64` (`ls /usr/lib/jvm` để xem).

Chạy thử một lần (lâu, CI mất 30–45 phút):

```bash
sudo -u coder -H bash -lc 'cd /srv/asalifeV2 && bash scripts/verify.sh > /tmp/verify-first.log 2>&1; echo exit=$?'
tail -20 /tmp/verify-first.log
```

✅ Kiểm tra: in ra `exit=0`. Lỗi thì xem đuôi log; thường gặp nhất là thiếu RAM (Gradle bị kill) hoặc sai `JAVA_HOME`.

## Bước 8. Claude Code hoặc Codex (máy ảo, user coder)

Chọn **một** trong hai (hoặc cả hai). Cài vào thư mục của coder, không cần root:

```bash
sudo -iu coder
npm config set prefix ~/.npm-global
echo 'export PATH=$HOME/.npm-global/bin:$PATH' >> ~/.profile && source ~/.profile
```

**Claude Code**

```bash
npm i -g @anthropic-ai/claude-code
```

Đăng nhập không cần trình duyệt trên máy ảo: trên **máy của bạn** chạy `claude setup-token`, đăng nhập gói Claude,
copy token nó in ra. Trên máy ảo (vẫn là coder):

```bash
nano ~/.claude-token                          # dán token, lưu
echo 'export CLAUDE_CODE_OAUTH_TOKEN=$(cat ~/.claude-token)' >> ~/.profile
chmod 600 ~/.claude-token && source ~/.profile
```

**Codex**

```bash
npm i -g @openai/codex
codex login --device-auth                     # mở link hiện ra trên máy của bạn, nhập mã, đăng nhập gói ChatGPT
```

Bản Codex cũ không có `--device-auth` thì chạy `codex login` trên máy của bạn rồi chép `~/.codex/auth.json` sang `~/.codex/` của coder.

Xong thì `exit` về user Grok.

✅ Kiểm tra (từ user Grok, đúng cách agent sẽ gọi):

```bash
sudo -u coder -H bash -lc 'cd /srv/asalifeV2 && claude -p --allowedTools "Read,Grep,Glob" "Liệt kê 3 thư mục chính của repo này"'
# hoặc
sudo -u coder -H bash -lc 'cd /srv/asalifeV2 && codex exec --sandbox read-only "Liệt kê 3 thư mục chính của repo này"'
```

Phải ra câu trả lời có nhắc `androidApp`, `shared`… và không đòi đăng nhập.

## Bước 9. Tạo lịch trong Grok

1. Trong Grok, tạo tác vụ định kỳ **mỗi 15 phút**.
2. Dán đoạn trong mục **Prompt lịch cho Grok** của [`issue-agent.md`](issue-agent.md), thay `<Claude Code | Codex>` bằng cái bạn chọn ở bước 8.
3. Dùng chính cuộc trò chuyện này để trả lời `duyệt #<số>` / `bỏ #<số>`: prompt nói Grok chỉ tin lời duyệt trong cuộc trò chuyện của lịch.

✅ Kiểm tra: đợi một lượt chạy. Trang Issues › Labels của repo có đủ 3 nhãn `ai:cho-duyet`, `ai:dang-lam`, `ai:bo-qua`.
Chưa có issue mới thì Grok không nhắn gì: đúng như dặn.

## Bước 10. Kiểm thử chấp nhận

Chạy đủ 12 kịch bản ở cuối [`issue-agent.md`](issue-agent.md). Chỉ dùng thật khi cả 12 đều đúng.

---

## Bảo trì

| Việc | Khi nào | Làm gì |
|---|---|---|
| Gia hạn token bot | trước khi hết hạn (bước 1, 90 ngày) | tạo token mới như bước 1.4, làm lại bước 5 |
| Cập nhật Claude/Codex | mỗi tháng | `sudo -u coder -H bash -lc 'npm update -g'` |
| Gia hạn token Claude | khi `claude -p` báo lỗi đăng nhập | chạy lại `claude setup-token` trên máy bạn, thay `~/.claude-token` của coder |
| Dọn ổ | khi `df -h` còn dưới 5 GB | `sudo -u coder -H rm -rf ~coder/.gradle/caches/build-cache-*` và `git -C /srv/asalifeV2 clean -fdX` khi agent không chạy |
| Bot ngừng trả lời | nghi hết quota hoặc lịch lỗi | xem quota Grok; xoá khoá kẹt: `rmdir /tmp/issue-agent.lock` |
| Tắt hẳn agent | khi cần | xoá lịch trong Grok, xoá token bot trên GitHub, gỡ bot khỏi Collaborators |
