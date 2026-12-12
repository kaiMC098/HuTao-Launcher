# Kế hoạch tách dần khỏi mã nguồn Zalith Launcher 2

## Mục tiêu

Biến HuTao-launcher thành một launcher có mã nguồn riêng, ổn định và dễ bảo trì,
trong khi vẫn tuân thủ đầy đủ GPL-3.0 của các dự án gốc.

## Nguyên tắc bắt buộc (GPL-3.0)

1. **Không xóa thông báo bản quyền gốc.** Các header `Zalith Launcher 2 / MovTery`,
   `Hello Minecraft! Launcher`, `SDL`, ... phải được giữ nguyên ở những tệp kế thừa.
2. **Đánh dấu rõ phần đã sửa.** Khi viết lại/thay đổi lớn một tệp, ghi thêm dòng
   `Modified by HuTao-launcher (2026)` bên dưới header gốc, kèm ngày.
3. **Phần viết mới hoàn toàn** dùng header của HuTao-launcher.
4. **Cung cấp mã nguồn đầy đủ** tương ứng với APK phát hành (đã là repo công khai).
5. **Ghi công upstream** trong README và màn hình giấy phép của app.

Tách khỏi Zalith **không có nghĩa là xóa dấu vết Zalith**; nghĩa là code mới không
còn phụ thuộc vào code cũ, còn phần cũ được thay thế dần.

## Hiện trạng (2026-12)

- ~857 tệp Kotlin trong module chính, ~838 tệp còn header Zalith.
- Các module `LayerController`, `CardGrid`, `Guide`, `ColorPicker`, `PetLib`
  cũng xuất phát từ MovTery/Zalith.
- Nền PojavLauncher (JVM/GLFW/SDL), HMCL (tiện ích phiên bản & thư viện) và SDL
  (zlib) nằm bên dưới Zalith.
- Phần do HuTao viết mới tập trung ở: `rust/`, `upgrade/`, `fixlag/`,
  `mod/diagnostics/`, `PetLib/rust/`, theme `HuTaoBrand`.

## Chiến lược: Strangler pattern

Thay vì fork toàn bộ rồi sửa, ta bọc phần cũ và thay từng vùng:

1. Giữ nguyên API công khai của module cũ.
2. Viết implementation mới trong package `com.hutao.*` (không sửa file gốc).
3. Chuyển call site sang implementation mới, có test so sánh hành vi.
4. Khi không còn call site, xóa module cũ khỏi build.

## Các giai đoạn

### Giai đoạn 0 - Đã làm
- [x] Ghi công upstream trong README.
- [x] Bổ sung Zalith/Pojav/HMCL vào màn hình giấy phép.
- [x] Tách các tính năng mới ra file riêng (`ModLaunchGuard`, `HuTaoBrand`, `ToggleKey`).
- [x] Sửa lỗi tổng hợp modpack và preflight mod.

### Giai đoạn 1 - Tầng dữ liệu & tiện ích (ưu tiên cao)
- [ ] Viết lại `utils/` (46 tệp) theo từng nhóm: file, network, string, logging.
- [ ] Viết lại `coroutine/TaskSystem` bằng API riêng.
- [ ] Thay `database/` bằng schema HuTao có mã hóa SQLCipher.

### Giai đoạn 2 - Tầng game
- [ ] Tách `game/launch` thành pipeline HuTao riêng (JVM args, preflight, renderer env).
- [ ] Viết lại `game/download` (engine, modpack, fixlag) - vùng ảnh hưởng nhiều lỗi nhất.
- [ ] Thay dần `game/version` (đọc/ghi manifest, mod metadata).

### Giai đoạn 3 - Giao diện
- [ ] Theme HuTaoBrand áp dụng mặc định (đã làm).
- [ ] Thay các màn hình lớn (`AccountElements`, `ModsManagerScreen`, `MainScreen`) bằng composition mới.
- [ ] Bỏ dependency vào các composable Zalith khi đã thay xong.

### Giai đoạn 4 - Module phụ thuộc
- [ ] `LayerController` -> control engine HuTao.
- [ ] `CardGrid`, `Guide`, `ColorPicker` -> module HuTao.
- [ ] `PetLib` -> giữ API nhưng thay lớp Kotlin/JNI.

### Giai đoạn 5 - Nền JVM/native
- [ ] `LWJGL/patches`: giữ tối thiểu, ghi rõ nguồn từng patch.
- [ ] `bridge/`, `org/libsdl/`: coi là nền tảng, không cố viết lại SDL.

## Định nghĩa "đã tách"

- Không còn module build nào chỉ chứa code Zalith chưa sửa.
- Mỗi package `com.hutao.*` có test riêng.
- Có thể build APK từ repo mà không cần bất kỳ repo Zalith nào khác.
- README và màn hình giấy phép ghi công đầy đủ upstream.

## Rủi ro

| Rủi ro | Giảm thiểu |
| --- | --- |
| Viết lại gây hồi quy | Test đối chiếu hành vi trước/sau từng module |
| Không build được mọi ABI | CI matrix 4 ABI + unit test |
| Vi phạm GPL | Giữ header gốc, ghi ngày sửa, review từng PR chạm code kế thừa |
| Thiếu thời gian | Ưu tiên vùng ảnh hưởng người dùng: download, launch, UI |
