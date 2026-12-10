#!/usr/bin/env bash
# Kiểm thử giao diện trên emulator: chụp màn hình các luồng chính + monkey test + thu crash.
# Mỗi bước được phép lỗi (ghi lại rồi chạy tiếp) để luôn có đủ ảnh/nhật ký.
APK="$1"; OUT="${2:-ui-out}"; PKG=com.vigo.docs
mkdir -p "$OUT/shots"
LOG="$OUT/steps.log"; : > "$LOG"
note(){ echo "[$(date +%T)] $*" | tee -a "$LOG"; }
N=0
shot(){ sleep "${2:-2}"; N=$((N+1)); local f; f=$(printf "%02d-%s" "$N" "$1"); adb exec-out screencap -p > "$OUT/shots/$f.png"; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/shots/$f.xml" >/dev/null 2>&1; note "shot $f"; }
dump(){ rm -f /tmp/ui.xml; adb shell rm -f /sdcard/ui.xml; local o; o=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1); adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || note "dump lỗi: $o"; }
tap(){ # tap "chữ" [thứ tự]
  dump; local xy; xy=$(python3 ci/find.py /tmp/ui.xml "$1" "${2:-0}") || { note "KHÔNG THẤY: $1"; return 1; }
  adb shell input tap $xy; note "tap '$1' @ $xy"; sleep 1.5; }
wait_for(){ # chờ "chữ" xuất hiện tối đa N giây
  for i in $(seq 1 "${2:-20}"); do dump; python3 ci/find.py /tmp/ui.xml "$1" >/dev/null && return 0; sleep 1; done; note "HẾT GIỜ CHỜ: $1"; return 1; }
back(){ adb shell input keyevent 4; sleep 1.2; }
swipe_up(){ adb shell input swipe 540 1700 540 600 300; sleep 1; }
home(){ adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 1; for i in 1 2 3 4 5; do dump; python3 ci/find.py /tmp/ui.xml "Trang chủ" >/dev/null && { tap "Trang chủ"; return; }; back; done; }
pick_file(){ # chọn tệp trong trình chọn tệp hệ thống (DocumentsUI)
  sleep 2
  dump; if ! python3 ci/find.py /tmp/ui.xml "$1" >/dev/null; then
    tap "Show roots" || tap "Hiện thư mục gốc" || true
    tap "Downloads" || tap "Tệp đã tải xuống" || true
  fi
  tap "$1"; }

note "== cài đặt"
adb install -r -g "$APK" 2>&1 | tee -a "$LOG"
adb shell cmd locale set-app-locales $PKG --locales vi-VN 2>&1 | tee -a "$LOG"
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1
for f in ci/samples/*; do adb push "$f" /sdcard/Download/ >/dev/null; adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/$(basename "$f")" >/dev/null; done
adb logcat -c

note "== khởi động lần đầu"
T0=$(date +%s%N)
adb shell am start -W -n $PKG/.MainActivity | tee -a "$LOG"
shot onboarding-1 2
dump; note "dump thử: $(head -c 600 /tmp/ui.xml 2>/dev/null)"
adb shell cmd locale get-app-locales $PKG 2>&1 | tee -a "$LOG"
tap "Tiếp" && shot onboarding-2 1
tap "Tiếp" && shot onboarding-3 1
tap "Bắt đầu" || tap "Bỏ qua"
shot home 2
tap "Tài liệu"; shot tab-tai-lieu
tap "Lịch sử"; shot tab-lich-su
tap "Cài đặt"; shot tab-cai-dat; swipe_up; shot tab-cai-dat-2
tap "Trang chủ"

note "== mở PDF"
tap "Mở" && pick_file "hop-dong-mau.pdf"; shot pdf-viewer 4
swipe_up; swipe_up; shot pdf-viewer-cuon 2
adb shell input tap 540 1200; shot pdf-viewer-cham 1
home

note "== mở Word / Excel / PowerPoint / TXT"
for f in bao-cao.docx chi-tieu.xlsx ke-hoach.pptx ghi-chu.txt; do
  tap "Mở" && pick_file "$f"; shot "mo-${f%%.*}" 4; home
done

note "== thư viện có tài liệu"
tap "Tài liệu"; shot thu-vien 2
tap "Trang chủ"; shot home-co-tai-lieu 2

note "== OCR ảnh"
tap "OCR" && pick_file "thong-bao.jpg"; shot ocr-chon-anh 3
tap "Nhận dạng" || tap "Bắt đầu" || true
shot ocr-dang-chay 2
wait_for "Đã lưu" 60 || true
shot ocr-studio 3
tap "Ảnh" && shot ocr-studio-anh 2
tap "Chữ" && shot ocr-studio-chu 2
tap "Chia đôi"
# sửa khối đầu tiên
dump; tap "Sửa" || true; shot ocr-sua-khoi 2
adb shell input text "ABC"; shot ocr-sua-khoi-go 2
back; back; tap "Xuất" && shot ocr-xuat 2; back
home

note "== PDF Studio"
tap "Sửa PDF" && { sleep 2; shot pdf-chon 2; tap "hop-dong-mau" ; shot pdf-studio 3; tap "Chú thích" && shot pdf-chu-thich 2; tap "Bảo mật" && shot pdf-bao-mat 2; }
home

note "== Chuyển đổi"
tap "Chuyển đổi" && shot chuyen-doi 2 && swipe_up && shot chuyen-doi-2 1
home

note "== Dịch"
tap "Dịch" && shot dich 2
dump; adb shell input tap 540 700; adb shell input text "Hello%sworld,%sthis%sis%sa%stest"; shot dich-go 3
tap "Tải về" && { sleep 40; shot dich-tai-goi 1; }
shot dich-ket-qua 3
back; home

note "== Quét"
tap "Quét" && shot quet 5
back; back; home

note "== chế độ tối + chữ lớn"
adb shell cmd uimode night yes; sleep 2; shot home-toi 2
tap "Tài liệu"; shot thu-vien-toi 2; tap "Trang chủ"
adb shell cmd uimode night no
adb shell settings put system font_scale 1.3; sleep 2; shot home-chu-lon 2
tap "Tài liệu"; shot thu-vien-chu-lon 2; tap "Trang chủ"
adb shell settings put system font_scale 1.0

note "== monkey"
adb shell monkey -p $PKG --throttle 120 --pct-syskeys 0 --pct-appswitch 2 -s 42 -v 4000 > "$OUT/monkey.txt" 2>&1
tail -5 "$OUT/monkey.txt" | tee -a "$LOG"
shot sau-monkey 2

note "== nhật ký"
adb logcat -d -b crash > "$OUT/crash.txt"
adb logcat -d > "$OUT/logcat-full.txt"
grep -n -E "FATAL EXCEPTION|ANR in|AndroidRuntime|$PKG.*Exception" "$OUT/logcat-full.txt" | head -100 > "$OUT/errors.txt"
adb shell dumpsys gfxinfo $PKG > "$OUT/gfxinfo.txt"
adb shell dumpsys meminfo $PKG > "$OUT/meminfo.txt"
note "crash lines: $(wc -l < "$OUT/crash.txt"), error lines: $(wc -l < "$OUT/errors.txt")"
exit 0
