/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.utils.logging

import java.io.File
import java.io.RandomAccessFile
import java.util.Locale

enum class ErrorCategory {
    MOD_CONFLICT,
    RENDERER_GPU,
    JAVA_VERSION,
    OUT_OF_MEMORY,
    NETWORK_AUTH,
    STORAGE_PERMISSION,
    NATIVE_LIBRARY,
    UNKNOWN
}

data class ErrorDiagnosis(
    val category: ErrorCategory,
    val title: String,
    val causeSummary: String,
    val matchedLogSnippet: String? = null,
    val fixSteps: List<String>
) {
    fun toDisplayText(isVietnamese: Boolean): String = buildString {
        append(if (isVietnamese) "Chẩn đoán: " else "Diagnosis: ").append(title)
        append("\n").append(if (isVietnamese) "Nguyên nhân: " else "Cause: ").append(causeSummary)
        matchedLogSnippet?.let {
            append("\n").append(if (isVietnamese) "Dòng log liên quan: " else "Log detail: ").append(it)
        }
        if (fixSteps.isNotEmpty()) {
            append("\n").append(if (isVietnamese) "Cần làm gì để sửa:" else "Recommended steps:")
            fixSteps.forEachIndexed { idx, step ->
                append("\n${idx + 1}. $step")
            }
        }
    }
}

object HuTaoErrorAnalyzer {

    private const val MAX_TAIL_BYTES: Long = 256L * 1024L

    fun defaultIsVietnamese(): Boolean =
        Locale.getDefault().language.equals("vi", ignoreCase = true)

    fun analyzeFileAndMessage(
        logFile: File?,
        messageText: String = "",
        exitCode: Int? = null,
        isVietnamese: Boolean = defaultIsVietnamese()
    ): ErrorDiagnosis {
        val tailParts = buildList {
            if (messageText.isNotBlank()) add(messageText)
            if (logFile != null && logFile.isFile) {
                readTailText(logFile).takeIf { it.isNotBlank() }?.let(::add)
                // Also inspect newest crash-report if logFile is inside or near gameDir
                findRecentCrashReport(logFile)?.let { reportFile ->
                    readTailText(reportFile).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
        return analyzeText(tailParts.joinToString("\n"), exitCode, isVietnamese)
    }

    fun analyzeText(
        logText: String,
        exitCode: Int? = null,
        isVietnamese: Boolean = defaultIsVietnamese()
    ): ErrorDiagnosis {
        val text = logText
        val lines = text.lines()

        // 1. Java Runtime version mismatch
        val classVerMatch = Regex("""class file version (\d+)\.\d+""").find(text)
        if (classVerMatch != null || text.contains("UnsupportedClassVersionError", ignoreCase = true)) {
            val major = classVerMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            val neededJava = when (major) {
                52 -> "Java 8"
                55 -> "Java 11"
                60 -> "Java 16"
                61 -> "Java 17"
                65 -> "Java 21"
                66 -> "Java 22"
                68 -> "Java 24"
                69 -> "Java 25"
                else -> major?.let { "Java ${(it - 44).coerceAtLeast(8)}" } ?: "Java 17 / Java 21"
            }
            val snippet = findFirstMatchingLine(lines, listOf("UnsupportedClassVersionError", "class file version"))
            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.JAVA_VERSION,
                    title = "Sai phiên bản Java Runtime ($neededJava)",
                    causeSummary = "Game hoặc Mod yêu cầu môi trường $neededJava nhưng phiên bản đang chạy dùng Java khác.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Vào Cài đặt phiên bản -> Môi trường Java và chọn $neededJava.",
                        "Hoặc vào Cài đặt Game -> bật \"Tự động chọn Java Runtime\".",
                        "Khởi động lại game để áp dụng JRE mới."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.JAVA_VERSION,
                    title = "Incompatible Java Runtime ($neededJava required)",
                    causeSummary = "The game or a mod requires $neededJava, which does not match the selected runtime.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Open Version Settings -> Java Runtime and select $neededJava.",
                        "Or enable \"Auto-pick Java Runtime\" in Game Settings.",
                        "Relaunch the game."
                    )
                )
            }
        }

        // 2. Out of memory / killed by system
        val oomKeywords = listOf(
            "OutOfMemoryError",
            "Java heap space",
            "Native memory allocation (mmap) failed",
            "insufficient memory for the Java Runtime Environment",
            "GC overhead limit exceeded"
        )
        if (oomKeywords.any { text.contains(it, ignoreCase = true) } || exitCode == 137 || exitCode == 9) {
            val snippet = findFirstMatchingLine(lines, oomKeywords + listOf("SIGKILL"))
            val isMmap = text.contains("mmap", ignoreCase = true) || exitCode == 137
            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.OUT_OF_MEMORY,
                    title = if (isMmap) "Thiếu RAM hệ thống hoặc cấp RAM JVM quá cao" else "Tràn bộ nhớ Java (OutOfMemory)",
                    causeSummary = if (isMmap) {
                        "Android đã ngắt tiến trình vì dung lượng RAM trống không đủ cho mức cấp phát JVM hiện tại."
                    } else {
                        "Game/Modpack tiêu thụ vượt quá mức RAM đã cấp cho JVM."
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Trên Trang chủ, bấm \"Tăng tốc RAM\" và \"Tối ưu tự động\" trong thẻ HuTao Boost.",
                        if (isMmap) "Giảm bớt Phân bổ RAM JVM trong Cài đặt Game (tránh để quá sát tổng RAM trống)." else "Tăng nhẹ Phân bổ RAM JVM (tối đa ~60% RAM trống của máy).",
                        "Giảm Tầm nhìn (Render Distance) hoặc tắt bớt Mod/Resource Pack HD quá nặng."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.OUT_OF_MEMORY,
                    title = if (isMmap) "Insufficient System RAM / Killed by OS" else "Java Out of Memory (OOM)",
                    causeSummary = if (isMmap) {
                        "Android terminated the game process because free RAM was lower than JVM allocation."
                    } else {
                        "Minecraft/mods exceeded the configured JVM memory heap."
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Tap \"Boost RAM\" and \"Auto Optimize\" on the HuTao Boost home card.",
                        if (isMmap) "Lower JVM RAM allocation in Game Settings so Android keeps enough headroom." else "Slightly increase JVM RAM allocation (keep within ~60% of free RAM).",
                        "Reduce Render Distance or disable heavy HD Resource Packs/mods."
                    )
                )
            }
        }

        // 3. Renderer / GPU / OpenGL / Vulkan / Shaders crash
        val rendererKeywords = listOf(
            "GLFW error 65542",
            "GLFW error 65543",
            "The driver does not appear to support OpenGL",
            "GLXBadFBConfig",
            "EGL_BAD_CONFIG",
            "OpenGL context creation failed",
            "Failed to create OpenGL",
            "libmobileglues",
            "libng_gl4es",
            "libgl4es",
            "libEGL_mesa",
            "libvulkan",
            "vkCreateDevice",
            "Shader compile failed",
            "glCompileShader",
            "iris.shader",
            "oculus"
        )
        if (rendererKeywords.any { text.contains(it, ignoreCase = true) }) {
            val snippet = findFirstMatchingLine(lines, rendererKeywords)
            val isVulkan = text.contains("vulkan", ignoreCase = true) ||
                text.contains("zink", ignoreCase = true) ||
                text.contains("vkCreateDevice", ignoreCase = true) ||
                text.contains("libEGL_mesa", ignoreCase = true)
            val isShader = text.contains("shader", ignoreCase = true) ||
                text.contains("glCompileShader", ignoreCase = true) ||
                text.contains("iris", ignoreCase = true) ||
                text.contains("oculus", ignoreCase = true)

            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.RENDERER_GPU,
                    title = when {
                        isShader -> "Lỗi Shader Pack hoặc trình kết xuất không tương thích Shader"
                        isVulkan -> "Lỗi trình kết xuất Vulkan / Zink trên GPU hiện tại"
                        else -> "Lỗi trình kết xuất đồ họa (Renderer / OpenGL)"
                    },
                    causeSummary = "Trình kết xuất (Renderer) hoặc Shader hiện tại không được GPU/driver thiết bị hỗ trợ cho phiên bản Minecraft này.",
                    matchedLogSnippet = snippet,
                    fixSteps = buildList {
                        add("Vào Cài đặt Renderer (hoặc thẻ HuTao Boost) đổi sang trình kết xuất phù hợp: thử \"Krypton Wrapper (GLES 3)\", \"MobileGlues\" hoặc \"GL4ES\".")
                        if (isVulkan) {
                            add("Nếu đang bật Zink/Turnip trên máy Dimensity, Helio hoặc Exynos, hãy chuyển về Krypton Wrapper hoặc tắt Turnip.")
                        }
                        if (isShader) {
                            add("Thử tắt Shader Pack hiện tại (vào Quản lý Shader hoặc đặt MobileGlues / Kopper Zink cho phiên bản hỗ trợ shader).")
                        } else {
                            add("Nếu dùng Minecraft 1.21.5+, ưu tiên chọn Krypton Wrapper hoặc MobileGlues thay cho GL4ES cũ.")
                        }
                    }
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.RENDERER_GPU,
                    title = when {
                        isShader -> "Shader Pack / Renderer Compatibility Error"
                        isVulkan -> "Vulkan / Zink Renderer Driver Error"
                        else -> "Graphics Renderer / OpenGL Context Error"
                    },
                    causeSummary = "The selected renderer or shader is not supported by your device GPU driver for this Minecraft version.",
                    matchedLogSnippet = snippet,
                    fixSteps = buildList {
                        add("Open Renderer Settings and switch between \"Krypton Wrapper\", \"MobileGlues\", or \"GL4ES\".")
                        if (isVulkan) {
                            add("Disable Zink/Turnip on non-Adreno GPUs (MediaTek Dimensity/Helio/Exynos) and switch back to Krypton Wrapper.")
                        }
                        if (isShader) {
                            add("Disable or replace the heavy Shader Pack, or use MobileGlues / Kopper Zink where supported.")
                        }
                    }
                )
            }
        }

        // 4. Mod loader / Mod conflict / Missing dependency / Mixin error
        val modKeywords = listOf(
            "ModResolutionException",
            "Incompatible mod set",
            "Incompatible mods found",
            "Could not find required mod",
            "Missing or unsupported mandatory dependencies",
            "MixinTransformerError",
            "MixinApplyError",
            "Mod loading has failed",
            "InvalidInjectionException",
            "Critical injection failure",
            "due to errors in the following mods",
            "net.fabricmc.loader",
            "net.minecraftforge.fml.ModLoadingException",
            "net.neoforged.fml.ModLoadingException"
        )
        if (modKeywords.any { text.contains(it, ignoreCase = true) }) {
            val snippet = findFirstMatchingLine(lines, modKeywords)
            val missingDepMatch = Regex("""(?:requires|Install)\s+([a-zA-Z0-9_\- ]+?)(?:,|\s+version|\s+or\s+|\.)""", RegexOption.IGNORE_CASE).find(text)
            val depHint = missingDepMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length in 2..40 }
            val mixinMatch = Regex("""(?:from|for) mod ([a-zA-Z0-9_\-]+)""", RegexOption.IGNORE_CASE).find(text)
            val culpritMod = mixinMatch?.groupValues?.getOrNull(1)

            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.MOD_CONFLICT,
                    title = culpritMod?.let { "Lỗi xung đột Mod: $it" } ?: "Lỗi Mod / Thiếu thư viện phụ thuộc (ModLoader)",
                    causeSummary = buildString {
                        append("Có mod bị xung đột Mixin, sai phiên bản Minecraft/ModLoader, hoặc thiếu mod thư viện phụ thuộc.")
                        if (depHint != null) append(" (Có thể liên quan tới: $depHint)")
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Kiểm tra chắc chắn Mod bạn cài đúng loại Loader (Fabric không chạy được mod Forge/NeoForge) và đúng phiên bản Minecraft.",
                        "Nếu thiếu mod nền (ví dụ Fabric API, Cloth Config, Architectury API, Kotlin for Forge...), hãy tải bổ sung trong mục Tải Mod.",
                        culpritMod?.let { "Thử vào Quản lý Mod tắt hoặc cập nhật mod \"$it\" rồi mở lại game." }
                            ?: "Vào Quản lý Mod tắt tạm các mod mới thêm gần đây để khoanh vùng mod gây lỗi."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.MOD_CONFLICT,
                    title = culpritMod?.let { "Mod Conflict Detected: $it" } ?: "Mod Compatibility / Dependency Error",
                    causeSummary = buildString {
                        append("A mod failed due to a Mixin conflict, loader/MC version mismatch, or missing dependency.")
                        if (depHint != null) append(" (Related: $depHint)")
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Verify all mods match your exact Minecraft version and ModLoader (do not mix Forge and Fabric mods).",
                        "Install required library mods (e.g., Fabric API, Cloth Config, Architectury API, Kotlin for Forge).",
                        culpritMod?.let { "Open Mods Manager and disable or update \"$it\"." }
                            ?: "Disable recently added mods in Mods Manager to isolate the conflicting mod."
                    )
                )
            }
        }

        // 5. Storage / permissions
        val storageKeywords = listOf(
            "No space left on device",
            "ENOSPC",
            "Permission denied",
            "EACCES",
            "Read-only file system"
        )
        if (storageKeywords.any { text.contains(it, ignoreCase = true) }) {
            val snippet = findFirstMatchingLine(lines, storageKeywords)
            val isFull = text.contains("No space", ignoreCase = true) || text.contains("ENOSPC", ignoreCase = true)
            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.STORAGE_PERMISSION,
                    title = if (isFull) "Bộ nhớ thiết bị đã đầy" else "Thiếu quyền truy cập tệp tin",
                    causeSummary = if (isFull) {
                        "Không còn đủ dung lượng trống để giải nén/ghi dữ liệu game hoặc modpack."
                    } else {
                        "Ứng dụng không có quyền ghi vào thư mục dữ liệu đã chọn."
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        if (isFull) "Dọn bớt dung lượng trống trên máy (khuyên trống tối thiểu 1-2 GB)." else "Mở Cài đặt Android -> Cấp quyền \"Truy cập tất cả tệp\" cho HuTao-launcher.",
                        "Kiểm tra lại Đường dẫn Game (Game Path) có tồn tại và ghi được không."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.STORAGE_PERMISSION,
                    title = if (isFull) "Device Storage Full" else "File Permission Denied",
                    causeSummary = if (isFull) {
                        "Not enough free storage space to extract or write game/mod files."
                    } else {
                        "The app lacks write permission for the target game folder."
                    },
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        if (isFull) "Free up storage space on your device (at least 1-2 GB recommended)." else "Grant \"All files access\" permission in Android Settings for HuTao-launcher.",
                        "Verify the selected Game Directory is writable."
                    )
                )
            }
        }

        // 6. Native library / ABI / OpenAL crash
        val nativeKeywords = listOf(
            "UnsatisfiedLinkError",
            "dlopen failed",
            "wrong ELF class",
            "SIGSEGV",
            "EXCEPTION_ACCESS_VIOLATION",
            "A fatal error has been detected by the Java Runtime Environment"
        )
        if (nativeKeywords.any { text.contains(it, ignoreCase = true) }) {
            val snippet = findFirstMatchingLine(lines, nativeKeywords)
            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.NATIVE_LIBRARY,
                    title = "Lỗi thư viện Native / Trình kết xuất bị crash (SIGSEGV)",
                    causeSummary = "Thư viện hệ thống (.so), plugin renderer hoặc driver đồ họa gặp sự cố bộ nhớ native khi khởi chạy.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Đổi sang trình kết xuất ổn định hơn như Krypton Wrapper hoặc GL4ES trong Cài đặt Renderer.",
                        "Kiểm tra đúng phiên bản APK theo CPU máy (đa số dùng arm64-v8a) và tắt tạm các plugin renderer ngoài nếu có.",
                        "Nếu lỗi lặp lại khi vào thế giới cũ, thử tạo hồ sơ phiên bản sạch hoặc kiểm tra mod nặng can thiệp native."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.NATIVE_LIBRARY,
                    title = "Native Library / Renderer Crash (SIGSEGV)",
                    causeSummary = "A native shared library (.so), renderer plugin, or GPU driver crashed during execution.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Switch to a stable built-in renderer (Krypton Wrapper or GL4ES) in Renderer Settings.",
                        "Ensure your installed APK matches your device CPU architecture (usually arm64-v8a).",
                        "Try disabling third-party renderer plugins or testing a clean profile."
                    )
                )
            }
        }

        // 7. Network / HTTP / Auth errors
        val netKeywords = listOf(
            "(403)", "HTTP 403", "(401)", "HTTP 401", "(400)", "HTTP 400", "(429)", "HTTP 429",
            "SocketTimeoutException", "UnknownHostException", "ConnectException",
            "SSLHandshakeException", "Handshake failed", "Failed to download", "Unable to resolve host"
        )
        if (netKeywords.any { text.contains(it, ignoreCase = true) }) {
            val snippet = findFirstMatchingLine(lines, netKeywords)
            return if (isVietnamese) {
                ErrorDiagnosis(
                    category = ErrorCategory.NETWORK_AUTH,
                    title = "Lỗi kết nối mạng / Tải tài nguyên hoặc Xác thực",
                    causeSummary = "Không thể kết nối hoặc máy chủ từ chối yêu cầu tải mod/modpack, tệp game hoặc xác thực tài khoản.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Kiểm tra Wi-Fi/4G ổn định và bấm thử lại.",
                        "Vào Cài đặt Launcher -> đổi \"Nguồn tải tài nguyên\" (Thử Auto hoặc Mirror) nếu bị chặn/chậm khi tải Mod.",
                        "Nếu lỗi đăng nhập Microsoft, xóa phiên đăng nhập cũ và đăng nhập lại qua WebView mới."
                    )
                )
            } else {
                ErrorDiagnosis(
                    category = ErrorCategory.NETWORK_AUTH,
                    title = "Network / Download / Authentication Error",
                    causeSummary = "Connection failed or the remote server rejected a download or login request.",
                    matchedLogSnippet = snippet,
                    fixSteps = listOf(
                        "Check your internet connection and retry.",
                        "In Launcher Settings, adjust \"Resource Download Source\" or retry from Modrinth/CurseForge.",
                        "If signing into Microsoft failed, remove the stale session and sign in again."
                    )
                )
            }
        }

        // 8. Fallback: scan generic error/exception lines
        val genericKeywords = listOf("FATAL", "Caused by:", "Exception:", "Error:", "[STDERR]", "ERROR]")
        val snippet = findFirstMatchingLine(lines, genericKeywords)
        return if (isVietnamese) {
            ErrorDiagnosis(
                category = ErrorCategory.UNKNOWN,
                title = exitCode?.let { "Tiến trình thoát bất thường (Mã lỗi $it)" } ?: "Phát hiện lỗi trong quá trình chạy",
                causeSummary = snippet?.let { "Tìm thấy thông báo lỗi gần nhất trong nhật ký bên dưới." }
                    ?: "Chưa xác định mẫu lỗi quen thuộc — hãy xem chi tiết log để kiểm tra mod/phiên bản.",
                matchedLogSnippet = snippet,
                fixSteps = listOf(
                    "Mở \"Xem log\" hoặc cuộn đọc dòng bắt đầu bằng ERROR / Exception / Caused by để thấy mod hoặc bước bị lỗi.",
                    "Thử chạy phiên bản Minecraft thuần (không mod) hoặc đổi Renderer sang Krypton Wrapper để kiểm tra.",
                    "Dùng nút Chia sẻ log nếu cần gửi file nhật ký kiểm tra sâu hơn."
                )
            )
        } else {
            ErrorDiagnosis(
                category = ErrorCategory.UNKNOWN,
                title = exitCode?.let { "Abnormal Exit (Code $it)" } ?: "Runtime / Task Error Detected",
                causeSummary = snippet?.let { "Extracted the most relevant error line from the log." }
                    ?: "No specific known crash signature matched; inspect the full log for ERROR/Exception lines.",
                matchedLogSnippet = snippet,
                fixSteps = listOf(
                    "Open \"View Log\" and look for lines containing ERROR / Exception / Caused by.",
                    "Test launching vanilla or switching renderer to Krypton Wrapper to isolate mod/renderer issues.",
                    "Share the log if further inspection is needed."
                )
            )
        }
    }

    private fun findFirstMatchingLine(lines: List<String>, keywords: List<String>): String? {
        for (i in lines.indices.reversed()) {
            val line = lines[i].trim()
            if (line.isEmpty() || line.startsWith("at ")) continue
            if (keywords.any { line.contains(it, ignoreCase = true) }) {
                return line.take(220)
            }
        }
        return null
    }

    private fun findRecentCrashReport(logFile: File): File? {
        val parent = logFile.parentFile ?: return null
        val candidates = listOf(
            File(parent, "crash-reports"),
            parent.parentFile?.let { File(it, "crash-reports") }
        ).filterNotNull()
        return candidates
            .filter { it.isDirectory }
            .flatMap { dir -> dir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.toList().orEmpty() }
            .maxByOrNull { it.lastModified() }
    }

    private fun readTailText(file: File): String = runCatching {
        val len = file.length()
        if (len <= MAX_TAIL_BYTES) {
            file.readText()
        } else {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(len - MAX_TAIL_BYTES)
                val buf = ByteArray(MAX_TAIL_BYTES.toInt())
                raf.readFully(buf)
                String(buf, Charsets.UTF_8).trimStart('\uFFFD')
            }
        }
    }.getOrDefault("")
}
