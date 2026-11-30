#!/data/data/com.termux/files/usr/bin/bash
# Cài server NSO lên Termux bằng một dòng:
#   curl -sL https://raw.githubusercontent.com/phamhuuviet04-lab/Nso_Project/main/termux_install.sh | bash
# Tải server từ GitHub về ~/nso_server, cài Java 21 + MariaDB, tạo database, tạo lệnh `nso` (menu) rồi bật server.
set -e
REPO=https://github.com/phamhuuviet04-lab/Nso_Project
DIR="$HOME/nso_server"

echo ">> Cài gói cần thiết (vài phút) ..."
yes | pkg update || true
pkg install -y git curl openjdk-21 mariadb nodejs maven || pkg install -y git curl openjdk-17 mariadb nodejs maven
[ -d "$HOME/storage" ] || termux-setup-storage || true

if [ -d "$DIR/.git" ]; then
    echo ">> Đã có $DIR, cập nhật ..."
    git -C "$DIR" checkout -- config.properties 2>/dev/null || true
    git -C "$DIR" pull --ff-only
else
    echo ">> Tải server NSO từ GitHub ..."
    git clone --depth 1 "$REPO" "$DIR"
fi

if [ -d "$HOME/storage/downloads" ]; then
    echo ">> Đang tải App Android NSO_Android_Offline_127.0.0.1.apk vào mục Download của điện thoại ..."
    curl -fsSL "$REPO/releases/download/v1.0.0/NSO_Android_Offline_127.0.0.1.apk" -o "$HOME/storage/downloads/NSO_Android_Offline_127.0.0.1.apk" || true
fi

chmod +x "$DIR/nso_termux.sh" "$DIR/run_vps_yeu.sh"
sed -i 's/\r$//' "$DIR/nso_termux.sh" "$DIR/run_vps_yeu.sh"
bash "$DIR/nso_termux.sh" setup
bash "$DIR/nso_termux.sh" start
echo
echo ">> Xong. Gõ:  nso   để mở menu (bật / tắt / cập nhật / sao lưu ...)"
