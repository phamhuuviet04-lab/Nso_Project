#!/data/data/com.termux/files/usr/bin/bash
# Cài tự động Server NSO + tải sẵn App Android (.apk) về điện thoại qua Wi-Fi
set -e
PC_URL="http://192.168.1.7:8080"
REPO="https://github.com/anhduc2003/Ninja-school-offline-"
DIR="$HOME/nso_server"

echo ">> [1/4] Cài đặt Java 21, MariaDB, Node.js, Git trên Termux ..."
yes | pkg update || true
pkg install -y git curl openjdk-21 mariadb nodejs || pkg install -y git curl openjdk-17 mariadb nodejs
[ -d "$HOME/storage" ] || termux-setup-storage || true

echo ">> [2/4] Tải dữ liệu gốc NSO (Map, Hình ảnh, Quái, Item) ..."
if [ -d "$DIR/.git" ]; then
    git -C "$DIR" checkout -- config.properties 2>/dev/null || true
    git -C "$DIR" pull --ff-only || true
else
    rm -rf "$DIR"
    git clone --depth 1 "$REPO" "$DIR"
fi

echo ">> [3/4] Tải bản Server Nso.jar + App Android NSO_Android_Offline_127.0.0.1.apk từ máy tính ..."
curl -fsSL "$PC_URL/Nso.jar" -o "$DIR/Nso.jar"
curl -fsSL "$PC_URL/nso_termux.sh" -o "$DIR/nso_termux.sh"
curl -fsSL "$PC_URL/run_vps_yeu.sh" -o "$DIR/run_vps_yeu.sh"
curl -fsSL "$PC_URL/nsoz.sql" -o "$DIR/SQL/nsoz.sql"
if [ -d "$HOME/storage/downloads" ]; then
    curl -fsSL "$PC_URL/NSO_Android_Offline_127.0.0.1.apk" -o "$HOME/storage/downloads/NSO_Android_Offline_127.0.0.1.apk"
    echo ">> Đã lưu App cài đặt NSO_Android_Offline_127.0.0.1.apk vào thư mục Download của điện thoại!"
fi

echo ">> [4/4] Khởi tạo Database MariaDB và bật Server NSO ..."
chmod +x "$DIR/nso_termux.sh" "$DIR/run_vps_yeu.sh"
sed -i 's/\r$//' "$DIR/nso_termux.sh" "$DIR/run_vps_yeu.sh"
bash "$DIR/nso_termux.sh" setup
bash "$DIR/nso_termux.sh" start
echo
echo "=========================================================="
echo " ✔ ĐÃ CÀI XONG SERVER NSO TRÊN ĐIỆN THOẠI!"
echo " - Gõ lệnh:  nso   để mở bảng điều khiển Server"
echo " - Mở trình Quản lý File trên điện thoại -> mục Download -> bấm cài NSO_Android_Offline_127.0.0.1.apk để vào chơi!"
echo "=========================================================="
