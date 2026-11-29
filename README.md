<p align="center">
  <img src="assets/hutao_banner.png" alt="HuTao-launcher Banner" width="100%" />
</p>

<h1 align="center">🔥 HuTao-launcher</h1>

<p align="center">
  <strong>Trình khởi chạy Minecraft: Java Edition tối ưu cho Android với kiến trúc Kotlin + Rust, giao diện màn hình ngang (Landscape) phong cách Hu Tao thế hệ mới và tự động thông báo cập nhật từ GitHub Releases.</strong>
</p>

---

## ✨ Giới thiệu

**HuTao-launcher** được tách độc lập khỏi mã nguồn gốc (`com.hutao.launcher`), thiết kế lại toàn bộ trải nghiệm sang **màn hình ngang (`sensorLandscape`)** kết hợp ngôn ngữ **Kotlin** (Coroutines, ViewBinding, Jetpack Lifecycle) cho tầng giao diện/ứng dụng và lõi native **Rust** (`rust/crates/hutao_*`) cho hiệu năng đa nhân vượt trội.

### Tính năng nổi bật
* **Kiến trúc tối ưu Kotlin + Rust**:
  * **Android / UI (`Kotlin`)**: Bất đồng bộ không chặn UI với Kotlin Coroutines, ViewBinding an toàn kiểu, và bộ thu thập thông số phần cứng trực tiếp (`SystemDiagnosticsHelper`).
  * **Native Core (`Rust`: `hutao_core`, `hutao_ui`, `hutao_native`, `hutao_awt`, `hutao_hooks`)**: Khởi chạy OpenJDK, Input RingBuffer chống tràn, AWT Bridge hoàn chỉnh và tối ưu cụm nhân theo SoC (`MediaTek Dimensity`, `Qualcomm Snapdragon`, `Samsung Exynos`).
* **Giao diện Landscape thế hệ mới**:
  * Thanh điều hướng cố định bên trái (**Trang chủ**, **Hồ sơ**, **Mod**, **Điều khiển**, **Cài đặt**, **Giới thiệu**) cùng bảng điều khiển 2 cột, thẻ kính tùy biến, và hiệu ứng hạt Hu Tao.
* **Trang Giới thiệu & Tự động cập nhật từ GitHub**:
  * Theo dõi bản phát hành mới trên **GitHub Releases**, gửi thông báo hệ thống + hiển thị biểu ngữ cập nhật trong ứng dụng, hỗ trợ tải và cài đặt APK trực tiếp.
* **Tự động build & phát hành trên GitHub Actions**:
  * Mỗi lần đẩy code hoặc tạo tag mới, CI tự động biên dịch 4 ABI Rust + Kotlin/Android và phát hành `HuTao-launcher-*.apk` lên GitHub Releases.

---

## 🛠️ Cấu trúc mã nguồn

```text
HuTao-launcher/
├── .github/workflows/build-apk.yml     # Build Rust 4 ABI, Kotlin/Android & tự động tạo GitHub Release
├── assets/hutao_banner.png             # Banner HuTao-launcher
├── app/                                # Module Android (package com.hutao.launcher)
│   └── src/main/java/com/hutao/launcher/
│       ├── LauncherActivity.kt         # Shell màn hình ngang & thanh điều hướng trái
│       ├── fragments/MainMenuFragment.kt
│       ├── rust/HuTaoNativeBridge.kt   # Cầu nối Kotlin <-> Rust JNI
│       ├── ui/AboutFragment.kt         # Trang Giới thiệu & thông số hệ thống
│       └── updater/                    # GitHubUpdateManager & trình cài APK
└── rust/crates/
    ├── hutao_core/                     # Xác thực, Profile, Modrinth & phân loại SoC
    ├── hutao_ui/                       # Trạng thái giao diện & bảng màu
    ├── hutao_native/                   # OpenJDK launcher, Input RingBuffer & EGL/OSMesa
    ├── hutao_awt/                      # Cầu nối Dalvik <-> HotSpot AWT/Caciocavallo
    └── hutao_hooks/                    # Linker hook & nạp driver Vulkan Turnip
```

## 📜 Giấy phép & Ghi công

Phát hành theo giấy phép **GNU GPLv3 / LGPLv3** (xem tệp `LICENSE`). Phát triển độc lập dưới thương hiệu **HuTao-launcher** trên nền công nghệ mã nguồn mở (OpenJDK, LWJGL3, Caciocavallo, GL4ES, Mesa Turnip).
