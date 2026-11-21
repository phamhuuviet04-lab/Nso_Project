#!/data/data/com.termux/files/usr/bin/bash
# Chạy server NSO trên điện thoại bằng Termux. Một lệnh làm tất cả, lần đầu tự cài:
#   bash run_termux.sh            (hoặc chạy thẳng từ Download: bash /sdcard/Download/Nso_Project/run_termux.sh)
set -e
SRC="$(cd "$(dirname "$0")" && pwd)"
HOME_DIR="$HOME/nso_server"

case "$SRC" in
    /sdcard/*|/storage/*)
        echo ">> Chép server vào $HOME_DIR ..."
        mkdir -p "$HOME_DIR"
        cp -r "$SRC"/. "$HOME_DIR"/
        exec bash "$HOME_DIR/run_termux.sh" "$@"
        ;;
esac
cd "$SRC"
chmod +x nso_termux.sh
bash nso_termux.sh setup
bash nso_termux.sh start
echo ">> Gõ:  nso   để mở menu (bật / tắt / log / cập nhật / sao lưu ...)"
