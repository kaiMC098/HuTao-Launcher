<p align="center">
  <img src="assets/hutao_banner.png" alt="HuTao-launcher Banner" width="100%" />
</p>

<h1 align="center">🔥 HuTao-launcher</h1>

<p align="center">
  <strong>Trình khởi chạy Minecraft: Java Edition hiện đại cho Android — xây dựng trên kiến trúc Jetpack Compose Material 3 Expressive kế thừa từ Zalith Launcher 2 kết hợp lõi tối ưu hóa phần cứng bằng Rust (<code>libhutao_engine.so</code>) và tự động cập nhật qua GitHub Releases.</strong>
</p>

---

## ✨ Giới thiệu

**HuTao-launcher** (`com.hutao.launcher`) tái cấu trúc toàn diện trải nghiệm launcher màn hình ngang trên Android theo chuẩn hiện đại:

* **Giao diện Jetpack Compose + Material 3 Expressive (`HuTaoLauncher/`)**:
  * Thiết kế màn hình chính 70/30 với thanh điều hướng trên, bảng lưới tính năng, thanh tác vụ kéo thả trái/phải, xem trước skin Minecraft 3D tương tác (`PetLib`), hiệu ứng hạt lửa Pyro **HuTao Embers**, và bảng màu mặc định **HuTao Pyro Crimson & Amber Gold**.
  * Tách thư mục game độc lập theo phiên bản, trình tải Game / Mod / Modpack / Shader / ResourcePack / World, quản lý tài khoản + Wardrobe skin, Trình quản lý tệp tích hợp Sora Code Editor (`TextMate`), **Terracotta P2P** chơi mạng không cần server riêng, và **LayerController** tùy biến nút cảm ứng nâng cao.
* **Động cơ Native Rust (`rust/crates/hutao_*` → `libhutao_engine.so`)**:
  * Nhận diện dòng SoC (`MediaTek Dimensity`, `Qualcomm Snapdragon`, `Samsung Exynos`, `Google Tensor`), tối ưu hóa biến môi trường đồ họa và gắn luồng game lên cụm nhân hiệu năng cao (`Big-Core Affinity`), hiển thị thông số thời gian thực ngay trong màn hình **Giới thiệu**.
* **Cập nhật tự động qua GitHub Releases**:
  * Tự kiểm tra bản phát hành mới từ `kaiMC098/HuTao-Launcher`, gửi **thông báo hệ thống Android**, hiển thị huy hiệu cập nhật trên thanh TopBar và hỗ trợ tải xuống / cài đặt APK trực tiếp ngay trong ứng dụng.

---

## 🛠️ Cấu trúc mã nguồn

```text
HuTao-launcher/
├── .github/workflows/build-apk.yml   # CI/CD: biên dịch Rust 4 ABI + PetLib + LWJGL + Android APK & phát hành GitHub Release
├── HuTaoLauncher/                    # Ứng dụng chính (Kotlin / Jetpack Compose / JNI NDK)
│   └── src/main/java/com/hutao/launcher/
│       ├── rust/                     # HuTaoNativeBridge & SystemDiagnosticsHelper (JNI <-> libhutao_engine.so)
│       ├── upgrade/                  # HuTaoGitHubUpdater (GitHub Releases API + cài APK qua FileProvider)
│       ├── notification/             # Kênh & thông báo cập nhật ứng dụng Android
│       └── ui/                       # Compose screens, Pyro Flame theme, HuTao Embers particle engine
├── PetLib/                           # Mô hình nhân vật 3D tương tác (Kotlin + Rust JNI)
├── LayerController/                  # Hệ thống bố cục nút điều khiển ảo nâng cao
├── Terracotta/                       # Kết nối P2P Multiplayer (TerracottaVPNService)
├── CardGrid/                         # Bố cục thẻ màn hình chính 70/30
├── ColorPicker/                      # Bộ chọn màu Material 3
├── Guide/                            # Hệ thống hướng dẫn tương tác
├── InputMap/                         # Ánh xạ phím GLFW / Android / Gamepad
├── LWJGL/                            # Các module LWJGL 3.3.3 / 3.4.1 & bản vá trỏ chuột
└── rust/crates/                      # Không gian làm việc Rust (hutao_core, hutao_ui, hutao_native -> libhutao_engine.so)
```

---

## 📜 Giấy phép & Ghi công

Phát hành theo giấy phép **GNU GPLv3** (xem tệp [LICENSE](LICENSE)).

Ghi nhận và tri ân các dự án mã nguồn mở nền tảng:
* **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** (MovTery & contributors) — Kiến trúc Jetpack Compose Material 3 và hệ sinh thái module cốt lõi.
* **PojavLauncher**, **FoldCraftLauncher (FCL)**, **HMCL**, **Terracotta**, **Modrinth App**, **Sora Editor**, **OpenJDK**, **LWJGL**.
