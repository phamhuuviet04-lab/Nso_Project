# Chạy server Ninja School Online (NSO) trên điện thoại (Termux)

Cơ chế quản lý server, database và đồng bộ dữ liệu qua GitHub được thiết kế **y hệt như bên Ngọc Rồng (NRO)**.
Server chạy trên nền Java 17/21 + MariaDB thuần, không cần root, chạy mượt từ Android 7 đến Android 14+.

## 1. Cách cài đặt lên Termux

### Cách A: Cài 1 dòng lệnh trực tiếp từ GitHub trên Termux (Khuyên dùng - Giống hệt NRO)
Mở **Termux** trên điện thoại, dán:
```bash
curl -sL https://raw.githubusercontent.com/phamhuuviet04-lab/Nso_Project/main/termux_install.sh | bash
```

### Cách B: Chép thư mục `Nso_Project` vào điện thoại (Không cần tải lại)
Chép thư mục `Nso_Project` vào thư mục `Download` của điện thoại, mở Termux và chạy:
```bash
termux-setup-storage
bash /sdcard/Download/Nso_Project/run_termux.sh
```

Script tự động:
1. Cài đặt Java 21 (hoặc 17), MariaDB, Node.js, Git.
2. Khởi tạo database `nsoz`, nạp dữ liệu từ `SQL/nsoz.sql`, tạo user database `nso` / `nso123`, cấu hình `config.properties`.
3. Tạo sẵn tài khoản Admin `TK: 1 / MK: 1` và `TK: admin / MK: 1` (và tự động đăng ký tài khoản mới khi bạn nhập bất kỳ tài khoản nào ở màn hình đăng nhập!).
4. Tạo lệnh tắt `nso` trên Termux, bật server ở cổng **14444** và Web Control Room ở cổng **18080**.

---

## 2. Dùng hằng ngày: Gõ `nso` trên Termux

Menu bấm 1 phím (không cần Enter), tự làm mới mỗi 15 giây (y hệt lệnh `nro`):
```text
 1 ▶ Bật server          (thanh tiến trình tới khi sẵn sàng; lỗi thì hiện cuối log)
 2 ■ Tắt server          3 ↻ Khởi động lại
 4 ≡ Xem log trực tiếp   (lỗi tô đỏ, Ctrl + C để thoát)
 5 ↓ Cập nhật từ GitHub  (tự bật lại server nếu đang chạy)
 6 ⇪ Sao lưu database    7 ⇩ Khôi phục database   (lưu ở Download/nso_backup)
 8 ⚙ Đổi RAM             (chọn mức có sẵn; nhập số không đơn vị = MB)
 G   Dữ liệu GitHub      L   Hướng dẫn hết lag
 0 ✕ Thoát (server vẫn chạy nền)
```
Có thể gõ lệnh trực tiếp: `nso start`, `nso stop`, `nso restart`, `nso log`, `nso update`, `nso backup`, `nso restore`, `nso ram`, `nso ip`, `nso github`.

---

## 3. Đồng bộ dữ liệu mã hoá qua GitHub (Phím G)
Database được nén và mã hoá AES-256-GCM bằng mật khẩu chung (`backup.key`), lưu tại `SQL/nsoz.sql.enc`:
- **1** Đặt mật khẩu mã hoá (mọi máy dùng chung mật khẩu này).
- **2** Đẩy dữ liệu lên GitHub ngay (hoặc chạy `day_du_lieu_github.bat` trên PC).
- **3** Tải dữ liệu từ GitHub và nạp đè vào máy này (hoặc chạy `nap_du_lieu_github.bat` trên PC).
- **4** Lưu token GitHub để đẩy tự động.

---

## 4. Lệnh Admin trong Game
- Đăng nhập bằng tài khoản **`1` / mật khẩu `1`** hoặc **`admin` / mật khẩu `1`** (hoặc bất kỳ tài khoản nào bạn tự nhập sẽ tự động được tạo mới với 100 triệu lượng & xu!).
- Khi vào trong game, mở khung chat và gõ:
  - `admin` : Mở **Menu Admin** trực tiếp trong game (Đi tới Map, Buff Yên/Xu/Lượng/Level, Nhận Item theo ID, Bật/Tắt chế độ sáng tạo, Lưu dữ liệu, Bảo trì).
  - Khi bật **Chế độ sáng tạo**, bạn có thể chat trực tiếp:
    - `level 130` (lên cấp 130)
    - `skill 60` (học chiêu thức theo cấp)
    - `body lv 90 up 16` (nhận trang bị 9x cộng 16)
    - `gem id 655 u 10` (nhận ngọc cấp 10, ID ngọc: 652=Huyền tinh, 653=Huyết ngọc, 654=Lam tinh, 655=Lục ngọc)
