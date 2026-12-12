<p align="center">
  <img src="assets/hutao_banner.png" alt="HuTao-launcher Banner" width="100%" />
</p>

<p align="center">
  <img src="HuTaoLauncher/src/main/ic_launcher-playstore.png" alt="HuTao-launcher Avatar" width="112" />
</p>

<h1 align="center">HuTao-launcher</h1>

<p align="center">
  <strong>Trình khởi chạy Minecraft: Java Edition độc lập cho Android — xây dựng bằng Jetpack Compose Material 3 Expressive, tăng tốc phần cứng bằng Rust Native Engine (<code>libhutao_engine.so</code>), tích hợp HuTao Boost, chẩn đoán lỗi Error Doctor và linh vật Hu Tao độc quyền.</strong>
</p>

<p align="center">
  <a href="https://github.com/kaiMC098/HuTao-Launcher/actions/workflows/build-apk.yml">
    <img src="https://github.com/kaiMC098/HuTao-Launcher/actions/workflows/build-apk.yml/badge.svg" alt="Build Status" />
  </a>
  <a href="https://github.com/kaiMC098/HuTao-Launcher/releases">
    <img src="https://img.shields.io/github/v/release/kaiMC098/HuTao-Launcher?color=e86343&label=Ph%C3%A1t%20h%C3%A0nh" alt="Latest Release" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPLv3-ff7252.svg" alt="License GPLv3" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-4caf50.svg" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/ABI-arm64%20%7C%20armv7%20%7C%20x86__64%20%7C%20x86-ff8a65.svg" alt="Supported ABIs" />
</p>

---

## Tổng quan & Giao diện bên trong Launcher

**HuTao-launcher** (`com.hutao.launcher`) là trình khởi chạy Minecraft: Java Edition độc lập được thiết kế tối ưu riêng cho màn hình ngang Android theo phong cách **Pyro Crimson & Amber Gold**. Mọi thành phần giao diện từ màn hình chính 70/30, trình duyệt Modrinth/CurseForge, bộ chỉnh Renderer cho đến thanh HUD trong game đều được tinh chỉnh để vận hành nhẹ, phản hồi nhanh và dễ sử dụng.

### Hình ảnh giao diện chính & các tính năng

| Màn hình Chính & HuTao Boost | Quản lý Phiên bản & Mods |
| :---: | :---: |
| <img src="assets/previews/01_home_boost.png" alt="Màn hình chính HuTao Boost và Pet 3D" width="100%" /> | <img src="assets/previews/02_versions_mods.png" alt="Quản lý phiên bản, Mods, Shaders và Saves" width="100%" /> |
| *Bố cục 70/30 trực quan: ActionMenu kèm mô hình 3D tự ngủ khi đứng yên (`25fps`), thẻ HuTao Boost dọn RAM, chỉnh đồ họa HD / FPS & lưới CardGrid kéo thả.* | *Quản lý Mod, Resource Pack, Shader Pack, Saves, ảnh chụp & Server riêng biệt theo từng phiên bản; bật/tắt nhanh từng Mod tức thì.* |

| Trung tâm Tải xuống Modrinth & CurseForge | Cài đặt Trình kết xuất & Giảm Lag |
| :---: | :---: |
| <img src="assets/previews/03_download_hub.png" alt="Tải Game, Mod, Modpack và Shader" width="100%" /> | <img src="assets/previews/04_settings_optimizer.png" alt="Cài đặt Trình kết xuất và Chế độ Siêu mượt" width="100%" /> |
| *Tìm và cài đặt Game, Mod, Modpack, Resource Pack, World & Shader từ Modrinth / CurseForge với bộ lọc phiên bản, Loader và hỗ trợ tìm theo ID.* | *Hỗ trợ NGGL4ES (GLES 3), MobileGlues, Kopper Zink (Vulkan/Turnip), GL4ES, Freedreno, Panfrost cùng chế độ Siêu mượt UI giảm tải GPU.* |

| HuTao Error Doctor & GitHub Auto-Updater | Giao diện HUD & Linh vật Hu Tao trong game |
| :---: | :---: |
| <img src="assets/previews/05_error_doctor_updater.png" alt="Error Doctor và Trình cập nhật GitHub" width="100%" /> | <img src="assets/previews/06_ingame_mascot_hud.png" alt="Ảnh chụp thực tế trong game với linh vật Hu Tao và FPS" width="100%" /> |
| *Tự động quét log crash (`latest_process.log`) chỉ rõ nguyên nhân lỗi Mod/Renderer và gợi ý cách sửa; tự động tải APK đúng kiến trúc từ GitHub Releases.* | *Ảnh chụp thực tế khi vào game: thanh hiển thị FPS gắn linh vật Hu Tao gọn gàng (có thể bật/tắt), nút mở GUI điều khiển nhanh & độ mượt cao.* |

> **Lưu ý về hình ảnh**: Ảnh thứ 6 (`06_ingame_mascot_hud.png`) là ảnh chụp màn hình thực tế trong game từ launcher; 5 ảnh giao diện còn lại là bản dựng minh họa theo đúng bố cục Material 3, bảng màu Pyro Crimson và các chức năng đang hoạt động trong mã nguồn.

---

## Tính năng nổi bật

- **Tối ưu hiệu năng sâu (Chống đơ & giảm lag màn hình Launcher)**:
  - **PetLib 3D Engine thông minh**: Tạo mô hình bất đồng bộ trên luồng nền (`Dispatchers.IO`), giới hạn ~25fps qua `Choreographer.postFrameCallbackDelayed`, tự động dừng vòng lặp khung hình sau 1.6s khi ở trạng thái tĩnh (`perfMode` / không chạm) hoặc khi rời màn hình Chính, giúp CPU/GPU nghỉ ngơi hoàn toàn.
  - **Compose Render Pipeline sạch**: Loại bỏ `CompositingStrategy.Offscreen` thừa trên chữ chạy ngắn (`Marquee`), rút gọn số coroutine animation trên mỗi thẻ (`SwapTimeline` & `AnimatedContext`), gỡ bỏ `IntrinsicSize` lồng nhau ở màn hình chính & thanh điều hướng, tránh đo lại kích thước thẻ `CardGrid` khi chỉ thay đổi vị trí kéo thả, và chuyển toàn bộ kiểm tra tệp/SoC sang `Dispatchers.IO`.
  - **Chế độ Siêu mượt (`Performance Mode`)**: Bật/tắt một chạm ngay từ **HuTao Boost**, giảm độ mờ kính, tắt hiệu ứng shimmer/fade nặng để ưu tiên 60–120Hz trên thiết bị cấu hình thấp.
- **HuTao Boost & Động cơ Rust Native (`libhutao_engine.so`)**:
  - Tự động nhận diện SoC (`Qualcomm Snapdragon`, `MediaTek Dimensity/Helio`, `Samsung Exynos`, `Google Tensor`, `x86_64`), đề xuất trình kết xuất tối ưu, tính mức RAM JVM an toàn và giải phóng bộ nhớ nền.
  - Hỗ trợ áp dụng nhanh Preset **Đồ họa HD** (scale 100%, chất lượng cao) hoặc **Tăng FPS** (tối ưu khoảng cách nhìn, hạt & tỷ lệ độ phân giải) đồng bộ thẳng vào `options.txt`.
- **HuTao Error Doctor**:
  - Khi tiến trình Minecraft gặp sự cố (`Exit Code != 0`), tự động phân tích log phát hiện xung đột Mod, thiếu thư viện phụ thuộc, lỗi trình kết xuất GLES/Vulkan hay thiếu RAM JVM, kèm hướng dẫn xử lý chi tiết cho người dùng.
- **Tự động cập nhật APK theo kiến trúc (`HuTaoGitHubUpdater`)**:
  - Kiểm tra bản phát hành mới từ GitHub Releases của `kaiMC098/HuTao-Launcher`, gửi thông báo hệ thống Android, chọn chính xác tệp APK theo ABI máy (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`), tải nền OkHttp có thanh tiến trình thực và cài đặt qua `FileProvider`.
- **Bộ công cụ chơi game toàn diện**:
  - Hỗ trợ **Java 8 / 17 / 21 / 25**, đa tài khoản (Microsoft / Offline + Wardrobe skin/cape 3D), **LayerController** chỉnh nút cảm ứng & tay cầm, **Terracotta P2P** nối mạng LAN từ xa không cần mở port, Trình quản lý tệp tích hợp **Sora Code Editor** & **NoteWeaver** (.nbs music player).

---

## Tải xuống & Cài đặt

Vào mục **[GitHub Releases](https://github.com/kaiMC098/HuTao-Launcher/releases)** để tải tệp APK mới nhất:

| Tệp APK | Thiết bị phù hợp |
| :--- | :--- |
| `HuTao-launcher-arm64-v8a.apk` | **Khuyên dùng** cho hầu hết điện thoại & máy tính bảng Android 64-bit (ARM64) |
| `HuTao-launcher-armeabi-v7a.apk` | Thiết bị Android đời cũ 32-bit (ARMv7) |
| `HuTao-launcher-x86_64.apk` / `x86.apk` | Giả lập Android trên PC, Chromebook hoặc Android x86 |
| `HuTao-launcher-all.apk` | Bản Universal gộp đầy đủ 4 kiến trúc ABI |

---

## Cấu trúc mã nguồn

```text
HuTao-launcher/
├── .github/workflows/build-apk.yml   # CI/CD: chạy Rust test, unit test, build Rust 4 ABI + PetLib + LWJGL + APK Release
├── assets/                           # Banner thương hiệu và bộ ảnh xem trước trong launcher (assets/previews/)
├── HuTaoLauncher/                    # Module ứng dụng chính (Jetpack Compose / Material 3 / JNI NDK)
│   └── src/main/java/com/hutao/launcher/
│       ├── game/                     # Quản lý phiên bản, tài khoản, modpack, renderer, plugin & khởi chạy JVM
│       ├── rust/                     # HuTaoNativeBridge, HuTaoOptimizer & SystemDiagnosticsHelper (JNI)
│       ├── upgrade/                  # HuTaoGitHubUpdater (GitHub Releases API + tải APK streaming + FileProvider)
│       ├── filemanager/              # Trình quản lý tệp & Sora Code Editor
│       ├── note_weaver/              # Bộ phát & trực quan hóa nhạc .nbs
│       └── ui/                       # Màn hình Compose, bảng màu Pyro Crimson, Error Doctor, HuTao HUD
├── PetLib/                           # Engine dựng mô hình nhân vật 3D tương tác (Kotlin + Rust JNI)
├── CardGrid/                         # Lưới thẻ màn hình chính 70/30 kéo thả mượt mà
├── LayerController/                  # Hệ thống bố cục nút điều khiển ảo nâng cao
├── ColorPicker/                      # Bộ chọn màu Material 3
├── Terracotta/                       # Dịch vụ VPN P2P Multiplayer (TerracottaVPNService)
├── InputMap/                         # Ánh xạ phím GLFW / Android / Gamepad
├── Guide/                            # Hệ thống hướng dẫn tương tác
├── LWJGL/                            # Các module LWJGL 3.3.3 / 3.4.1 & bản vá con trỏ chuột
└── rust/crates/                      # Workspace Rust (hutao_core, hutao_ui, hutao_native -> libhutao_engine.so)
```

---

## Tự biên dịch (Build from Source)

Yêu cầu môi trường: **JDK 8, JDK 17, JDK 21**, **Android SDK + NDK `25.2.9519653`**, **Rust toolchain + `cargo-ndk`**.

```bash
# 1. Chạy unit test Rust
cargo test --manifest-path rust/Cargo.toml -p hutao_core -p hutao_ui

# 2. Biên dịch libhutao_engine.so cho kiến trúc ARM64
(cd rust && cargo ndk -P 26 -t arm64-v8a -o ../HuTaoLauncher/src/main/jniLibs build --release)

# 3. Biên dịch bản vá LWJGL & APK Debug cho ARM64
./gradlew :LWJGL:buildLwjgl --no-daemon
./gradlew :HuTaoLauncher:assembleDebug -Darch=arm64 --no-daemon

# 4. Chạy Unit Test Kotlin/Android
./gradlew :CardGrid:testDebugUnitTest :HuTaoLauncher:testDebugUnitTest -Darch=arm64 --no-daemon
```

---

## Nguồn gốc & ghi công upstream

HuTao-launcher là bản phát triển độc lập từ mã nguồn mở, không phải sản phẩm chính thức của các dự án dưới đây:

| Dự án | Vai trò trong HuTao-launcher | Giấy phép |
| --- | --- | --- |
| **Zalith Launcher 2** (MovTery) | Nền launcher Android ban đầu | GPL-3.0 |
| **PojavLauncher** | Kiến trúc chạy Minecraft Java trên Android | GPL-3.0 |
| **Hello Minecraft! Launcher (HMCL)** | Một số tiện ích xử lý phiên bản/thư viện | GPL-3.0 |
| **SDL3 / sdl2-compat** | Cửa sổ và input native | Zlib |

Các tệp kế thừa giữ nguyên thông báo bản quyền gốc. Phần mới hoặc đã sửa đổi thuộc bản quyền HuTao-launcher. Kế hoạch tách dần khỏi mã nguồn gốc nằm tại [docs/UPSTREAM_MIGRATION.md](docs/UPSTREAM_MIGRATION.md).

---

## Giấy phép & Ghi công

Phát hành theo giấy phép **GNU General Public License v3.0** — xem chi tiết tại tệp [LICENSE](LICENSE).

Ghi nhận các dự án và thư viện mã nguồn mở trong hệ sinh thái Android Java Launcher:
- **OpenJDK**, **LWJGL 3**, **GL4ES / NGGL4ES / MobileGlues / Mesa Zink & Turnip**
- **Sora Editor**, **Terracotta / EasyTier**, **Modrinth API**, **CurseForge API**, **Coil 3**, **OkHttp**
