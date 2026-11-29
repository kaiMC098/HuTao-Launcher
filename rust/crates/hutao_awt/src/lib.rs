use jni::objects::{JClass, JString};
use jni::sys::{
    jboolean, jclass, jint, jintArray, jlong, jobject, jmethodID, jstring, jvalue, JavaVM,
    JNI_FALSE, JNI_VERSION_1_4,
};
use jni::JNIEnv;
use once_cell::sync::Lazy;
use std::ffi::{c_void, CString};
use std::sync::Mutex;

struct AwtVmBridge {
    dalvik_vm: *mut JavaVM,
    hotspot_vm: *mut JavaVM,
    // HotSpot cached Cacio classes & methods
    ctc_screen_cls: jclass,
    mid_get_screen_rgb: jmethodID,
    ctc_input_cls: jclass,
    mid_receive_data: jmethodID,
    ctc_clipboard_cls: jclass,
    mid_clipboard_received: jmethodID,
    // Dalvik cached MainActivity class & methods
    main_activity_cls: jclass,
    mid_query_clipboard: jmethodID,
    mid_put_clipboard: jmethodID,
    mid_open_path: jmethodID,
    mid_open_link: jmethodID,
}

unsafe impl Send for AwtVmBridge {}
unsafe impl Sync for AwtVmBridge {}

impl AwtVmBridge {
    const fn new() -> Self {
        Self {
            dalvik_vm: std::ptr::null_mut(),
            hotspot_vm: std::ptr::null_mut(),
            ctc_screen_cls: std::ptr::null_mut(),
            mid_get_screen_rgb: std::ptr::null_mut(),
            ctc_input_cls: std::ptr::null_mut(),
            mid_receive_data: std::ptr::null_mut(),
            ctc_clipboard_cls: std::ptr::null_mut(),
            mid_clipboard_received: std::ptr::null_mut(),
            main_activity_cls: std::ptr::null_mut(),
            mid_query_clipboard: std::ptr::null_mut(),
            mid_put_clipboard: std::ptr::null_mut(),
            mid_open_path: std::ptr::null_mut(),
            mid_open_link: std::ptr::null_mut(),
        }
    }
}

static AWT_BRIDGE: Lazy<Mutex<AwtVmBridge>> = Lazy::new(|| Mutex::new(AwtVmBridge::new()));

unsafe fn clear_exception(raw_env: *mut jni::sys::JNIEnv) -> bool {
    if raw_env.is_null() {
        return false;
    }
    if let Some(ex_check) = (**raw_env).ExceptionCheck {
        if ex_check(raw_env) != JNI_FALSE {
            if let Some(ex_clear) = (**raw_env).ExceptionClear {
                ex_clear(raw_env);
            }
            return true;
        }
    }
    false
}

unsafe fn find_global_class(raw_env: *mut jni::sys::JNIEnv, name: &str) -> jclass {
    let (Some(find_cls), Some(new_global), Some(del_local)) = (
        (**raw_env).FindClass,
        (**raw_env).NewGlobalRef,
        (**raw_env).DeleteLocalRef,
    ) else {
        return std::ptr::null_mut();
    };
    let Ok(c_name) = CString::new(name) else {
        return std::ptr::null_mut();
    };
    let local = find_cls(raw_env, c_name.as_ptr());
    if local.is_null() || clear_exception(raw_env) {
        return std::ptr::null_mut();
    }
    let global = new_global(raw_env, local) as jclass;
    del_local(raw_env, local);
    global
}

unsafe fn find_static_method(
    raw_env: *mut jni::sys::JNIEnv,
    cls: jclass,
    name: &str,
    sig: &str,
) -> jmethodID {
    if raw_env.is_null() || cls.is_null() {
        return std::ptr::null_mut();
    }
    let (Ok(cn), Ok(cs)) = (CString::new(name), CString::new(sig)) else {
        return std::ptr::null_mut();
    };
    let Some(get_mid) = (**raw_env).GetStaticMethodID else {
        return std::ptr::null_mut();
    };
    let mid = get_mid(raw_env, cls, cn.as_ptr(), cs.as_ptr());
    if clear_exception(raw_env) {
        return std::ptr::null_mut();
    }
    mid
}

#[no_mangle]
pub unsafe extern "system" fn JNI_OnLoad(vm: *mut JavaVM, _reserved: *mut c_void) -> jint {
    if let Ok(mut st) = AWT_BRIDGE.lock() {
        if st.dalvik_vm.is_null() {
            st.dalvik_vm = vm;
        } else if st.dalvik_vm != vm {
            st.hotspot_vm = vm;
        }
    }
    JNI_VERSION_1_4
}

unsafe fn ensure_hotspot_cacio(raw_env: *mut jni::sys::JNIEnv) {
    let need_init = AWT_BRIDGE
        .lock()
        .map(|st| st.ctc_screen_cls.is_null())
        .unwrap_or(false);
    if !need_init || raw_env.is_null() {
        return;
    }

    let prefixes = [
        "com/github/caciocavallosilano/cacio/ctc",
        "net/java/openjdk/cacio/ctc",
    ];
    let mut screen_cls = std::ptr::null_mut();
    let mut mid_rgb = std::ptr::null_mut();
    let mut input_cls = std::ptr::null_mut();
    let mut mid_input = std::ptr::null_mut();
    let mut clip_cls = std::ptr::null_mut();
    let mut mid_clip = std::ptr::null_mut();

    for pfx in prefixes {
        let sc = find_global_class(raw_env, &format!("{}/CTCScreen", pfx));
        if !sc.is_null() {
            screen_cls = sc;
            mid_rgb = find_static_method(raw_env, sc, "getCurrentScreenRGB", "()[I");
            input_cls = find_global_class(raw_env, &format!("{}/CTCAndroidInput", pfx));
            mid_input = find_static_method(raw_env, input_cls, "receiveData", "(IIIII)V");
            clip_cls = find_global_class(raw_env, &format!("{}/CTCClipboard", pfx));
            mid_clip = find_static_method(
                raw_env,
                clip_cls,
                "systemClipboardDataReceived",
                "(Ljava/lang/String;Ljava/lang/String;)V",
            );
            break;
        }
    }

    if !screen_cls.is_null() {
        if let Ok(mut st) = AWT_BRIDGE.lock() {
            if st.ctc_screen_cls.is_null() {
                st.ctc_screen_cls = screen_cls;
                st.mid_get_screen_rgb = mid_rgb;
                st.ctc_input_cls = input_cls;
                st.mid_receive_data = mid_input;
                st.ctc_clipboard_cls = clip_cls;
                st.mid_clipboard_received = mid_clip;
            }
        }
    }
}

unsafe fn ensure_dalvik_main_activity(raw_env: *mut jni::sys::JNIEnv) {
    let need_init = AWT_BRIDGE
        .lock()
        .map(|st| st.main_activity_cls.is_null())
        .unwrap_or(false);
    if !need_init || raw_env.is_null() {
        return;
    }

    let cls = find_global_class(raw_env, "com/hutao/launcher/MainActivity");
    if cls.is_null() {
        return;
    }
    let mid_q = find_static_method(raw_env, cls, "querySystemClipboard", "()V");
    let mid_p = find_static_method(
        raw_env,
        cls,
        "putClipboardData",
        "(Ljava/lang/String;Ljava/lang/String;)V",
    );
    let mid_op = find_static_method(raw_env, cls, "openPath", "(Ljava/lang/String;)V");
    let mid_ol = find_static_method(raw_env, cls, "openLink", "(Ljava/lang/String;)V");

    if let Ok(mut st) = AWT_BRIDGE.lock() {
        if st.main_activity_cls.is_null() {
            st.main_activity_cls = cls;
            st.mid_query_clipboard = mid_q;
            st.mid_put_clipboard = mid_p;
            st.mid_open_path = mid_op;
            st.mid_open_link = mid_ol;
        }
    }
}

fn jstring_to_rust(env: &mut JNIEnv, s: &JString) -> Option<String> {
    if s.is_null() {
        return None;
    }
    env.get_string(s)
        .ok()
        .map(|js| js.to_str().unwrap_or_default().to_string())
}

unsafe fn call_dalvik_void_str1(target: &str, arg: Option<String>) {
    let dalvik_vm = AWT_BRIDGE.lock().map(|st| st.dalvik_vm).unwrap_or(std::ptr::null_mut());
    if dalvik_vm.is_null() {
        return;
    }
    let Ok(jvm) = jni::JavaVM::from_raw(dalvik_vm) else {
        return;
    };
    let Ok(dvm_env) = jvm.attach_current_thread() else {
        return;
    };
    let raw_env = dvm_env.get_raw();
    ensure_dalvik_main_activity(raw_env);
    let (cls, mid) = {
        let Ok(st) = AWT_BRIDGE.lock() else {
            return;
        };
        let m = match target {
            "query" => st.mid_query_clipboard,
            "open_path" => st.mid_open_path,
            "open_link" => st.mid_open_link,
            _ => std::ptr::null_mut(),
        };
        (st.main_activity_cls, m)
    };
    if cls.is_null() || mid.is_null() {
        return;
    }
    let Some(call_void) = (**raw_env).CallStaticVoidMethodA else {
        return;
    };
    if target == "query" {
        call_void(raw_env, cls, mid, std::ptr::null());
        clear_exception(raw_env);
        return;
    }
    let mut jarg: jobject = std::ptr::null_mut();
    if let Some(txt) = arg {
        if let (Some(new_utf), Ok(cs)) = ((**raw_env).NewStringUTF, CString::new(txt)) {
            jarg = new_utf(raw_env, cs.as_ptr()) as jobject;
        }
    }
    let args = [jvalue { l: jarg }];
    call_void(raw_env, cls, mid, args.as_ptr());
    clear_exception(raw_env);
    if !jarg.is_null() {
        if let Some(del_local) = (**raw_env).DeleteLocalRef {
            del_local(raw_env, jarg);
        }
    }
}

unsafe fn call_dalvik_put_clipboard(data: Option<String>, mime: Option<String>) {
    let dalvik_vm = AWT_BRIDGE.lock().map(|st| st.dalvik_vm).unwrap_or(std::ptr::null_mut());
    if dalvik_vm.is_null() {
        return;
    }
    let Ok(jvm) = jni::JavaVM::from_raw(dalvik_vm) else {
        return;
    };
    let Ok(dvm_env) = jvm.attach_current_thread() else {
        return;
    };
    let raw_env = dvm_env.get_raw();
    ensure_dalvik_main_activity(raw_env);
    let (cls, mid) = {
        let Ok(st) = AWT_BRIDGE.lock() else {
            return;
        };
        (st.main_activity_cls, st.mid_put_clipboard)
    };
    if cls.is_null() || mid.is_null() {
        return;
    }
    let Some(call_void) = (**raw_env).CallStaticVoidMethodA else {
        return;
    };
    let make_jstr = |opt: Option<String>| -> jobject {
        if let Some(txt) = opt {
            if let (Some(new_utf), Ok(cs)) = ((**raw_env).NewStringUTF, CString::new(txt)) {
                return new_utf(raw_env, cs.as_ptr()) as jobject;
            }
        }
        std::ptr::null_mut()
    };
    let jd = make_jstr(data);
    let jm = make_jstr(mime);
    let args = [jvalue { l: jd }, jvalue { l: jm }];
    call_void(raw_env, cls, mid, args.as_ptr());
    clear_exception(raw_env);
    if let Some(del_local) = (**raw_env).DeleteLocalRef {
        if !jd.is_null() {
            del_local(raw_env, jd);
        }
        if !jm.is_null() {
            del_local(raw_env, jm);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_hutao_launcher_AWTInputBridge_nativeSendData(
    _env: JNIEnv,
    _class: JClass,
    t: jint,
    i1: jint,
    i2: jint,
    i3: jint,
    i4: jint,
) {
    let hotspot_vm = AWT_BRIDGE.lock().map(|st| st.hotspot_vm).unwrap_or(std::ptr::null_mut());
    if hotspot_vm.is_null() {
        return;
    }
    unsafe {
        let Ok(jvm) = jni::JavaVM::from_raw(hotspot_vm) else {
            return;
        };
        let Ok(hs_env) = jvm.attach_current_thread() else {
            return;
        };
        let raw_hs = hs_env.get_raw();
        ensure_hotspot_cacio(raw_hs);
        let (cls, mid) = {
            let Ok(st) = AWT_BRIDGE.lock() else {
                return;
            };
            (st.ctc_input_cls, st.mid_receive_data)
        };
        if cls.is_null() || mid.is_null() {
            return;
        }
        if let Some(call_void) = (**raw_hs).CallStaticVoidMethodA {
            let args = [
                jvalue { i: t },
                jvalue { i: i1 },
                jvalue { i: i2 },
                jvalue { i: i3 },
                jvalue { i: i4 },
            ];
            call_void(raw_hs, cls, mid, args.as_ptr());
            clear_exception(raw_hs);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_hutao_launcher_AWTInputBridge_nativeClipboardReceived(
    mut env: JNIEnv,
    _class: JClass,
    data: JString,
    mime: JString,
) {
    let data_str = jstring_to_rust(&mut env, &data);
    let mime_str = jstring_to_rust(&mut env, &mime);
    let hotspot_vm = AWT_BRIDGE.lock().map(|st| st.hotspot_vm).unwrap_or(std::ptr::null_mut());
    if hotspot_vm.is_null() {
        return;
    }
    unsafe {
        let Ok(jvm) = jni::JavaVM::from_raw(hotspot_vm) else {
            return;
        };
        let Ok(hs_env) = jvm.attach_current_thread() else {
            return;
        };
        let raw_hs = hs_env.get_raw();
        ensure_hotspot_cacio(raw_hs);
        let (cls, mid) = {
            let Ok(st) = AWT_BRIDGE.lock() else {
                return;
            };
            (st.ctc_clipboard_cls, st.mid_clipboard_received)
        };
        if cls.is_null() || mid.is_null() {
            return;
        }
        let make_jstr = |opt: Option<String>| -> jobject {
            if let Some(txt) = opt {
                if let (Some(new_utf), Ok(cs)) = ((**raw_hs).NewStringUTF, CString::new(txt)) {
                    return new_utf(raw_hs, cs.as_ptr()) as jobject;
                }
            }
            std::ptr::null_mut()
        };
        let jd = make_jstr(data_str);
        let jm = make_jstr(mime_str);
        if let Some(call_void) = (**raw_hs).CallStaticVoidMethodA {
            let args = [jvalue { l: jd }, jvalue { l: jm }];
            call_void(raw_hs, cls, mid, args.as_ptr());
            clear_exception(raw_hs);
        }
        if let Some(del_local) = (**raw_hs).DeleteLocalRef {
            if !jd.is_null() {
                del_local(raw_hs, jd);
            }
            if !jm.is_null() {
                del_local(raw_hs, jm);
            }
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_hutao_launcher_AWTInputBridge_nativeMoveWindow(
    _env: JNIEnv,
    _class: JClass,
    _xoff: jint,
    _yoff: jint,
) {}

#[no_mangle]
pub extern "system" fn Java_com_hutao_launcher_utils_JREUtils_renderAWTScreenFrame(
    env: JNIEnv,
    _class: JClass,
) -> jintArray {
    let hotspot_vm = AWT_BRIDGE.lock().map(|st| st.hotspot_vm).unwrap_or(std::ptr::null_mut());
    if hotspot_vm.is_null() {
        return std::ptr::null_mut();
    }

    let pixels: Option<Vec<i32>> = unsafe {
        let Ok(jvm) = jni::JavaVM::from_raw(hotspot_vm) else {
            return std::ptr::null_mut();
        };
        let Ok(hs_env) = jvm.attach_current_thread() else {
            return std::ptr::null_mut();
        };
        let raw_hs = hs_env.get_raw();
        ensure_hotspot_cacio(raw_hs);
        let (cls, mid) = {
            let Ok(st) = AWT_BRIDGE.lock() else {
                return std::ptr::null_mut();
            };
            (st.ctc_screen_cls, st.mid_get_screen_rgb)
        };
        if cls.is_null() || mid.is_null() {
            return std::ptr::null_mut();
        }
        let Some(call_obj) = (**raw_hs).CallStaticObjectMethodA else {
            return std::ptr::null_mut();
        };
        let arr_obj = call_obj(raw_hs, cls, mid, std::ptr::null()) as jintArray;
        if clear_exception(raw_hs) || arr_obj.is_null() {
            return std::ptr::null_mut();
        }
        let mut out = None;
        if let (Some(get_len), Some(get_reg)) =
            ((**raw_hs).GetArrayLength, (**raw_hs).GetIntArrayRegion)
        {
            let len = get_len(raw_hs, arr_obj as jni::sys::jarray);
            if len > 0 {
                let mut buf = vec![0i32; len as usize];
                get_reg(raw_hs, arr_obj, 0, len, buf.as_mut_ptr());
                if !clear_exception(raw_hs) {
                    out = Some(buf);
                }
            }
        }
        if let Some(del_local) = (**raw_hs).DeleteLocalRef {
            del_local(raw_hs, arr_obj as jobject);
        }
        out
    };

    let Some(buf) = pixels else {
        return std::ptr::null_mut();
    };
    let Ok(out_arr) = env.new_int_array(buf.len() as i32) else {
        return std::ptr::null_mut();
    };
    if env.set_int_array_region(&out_arr, 0, &buf).is_err() {
        return std::ptr::null_mut();
    }
    out_arr.into_raw()
}

// --- Java 8 Cacio (net.java.openjdk.cacio.ctc.*) ---
#[no_mangle]
pub extern "system" fn Java_net_java_openjdk_cacio_ctc_CTCClipboard_nQuerySystemClipboard(
    _env: JNIEnv,
    _class: JClass,
) {
    unsafe { call_dalvik_void_str1("query", None); }
}

#[no_mangle]
pub extern "system" fn Java_net_java_openjdk_cacio_ctc_CTCClipboard_nPutClipboardData(
    mut env: JNIEnv,
    _class: JClass,
    data: JString,
    mime: JString,
) {
    let d = jstring_to_rust(&mut env, &data);
    let m = jstring_to_rust(&mut env, &mime);
    unsafe { call_dalvik_put_clipboard(d, m); }
}

#[no_mangle]
pub extern "system" fn Java_net_java_openjdk_cacio_ctc_CTCDesktopPeer_openFile(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) {
    let p = jstring_to_rust(&mut env, &path);
    unsafe { call_dalvik_void_str1("open_path", p); }
}

#[no_mangle]
pub extern "system" fn Java_net_java_openjdk_cacio_ctc_CTCDesktopPeer_openUri(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
) {
    let u = jstring_to_rust(&mut env, &uri);
    unsafe { call_dalvik_void_str1("open_link", u); }
}

// --- Java 17+ Cacio (com.github.caciocavallosilano.cacio.ctc.*) ---
#[no_mangle]
pub extern "system" fn Java_com_github_caciocavallosilano_cacio_ctc_CTCClipboard_nQuerySystemClipboard(
    _env: JNIEnv,
    _class: JClass,
) {
    unsafe { call_dalvik_void_str1("query", None); }
}

#[no_mangle]
pub extern "system" fn Java_com_github_caciocavallosilano_cacio_ctc_CTCClipboard_nPutClipboardData(
    mut env: JNIEnv,
    _class: JClass,
    data: JString,
    mime: JString,
) {
    let d = jstring_to_rust(&mut env, &data);
    let m = jstring_to_rust(&mut env, &mime);
    unsafe { call_dalvik_put_clipboard(d, m); }
}

#[no_mangle]
pub extern "system" fn Java_java_awt_AWTEvent_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Component_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Container_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Window_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Frame_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Dialog_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Cursor_initIDs(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_Cursor_finalizeImpl(_e: JNIEnv, _c: JClass, _p: jlong) {}
#[no_mangle]
pub extern "system" fn Java_java_awt_AWTEvent_nativeSetSource(
    _e: JNIEnv,
    _o: jni::objects::JObject,
    _s: jni::objects::JObject,
) {}
#[no_mangle]
pub extern "system" fn Java_sun_awt_SunToolkit_closeSplashScreen(_e: JNIEnv, _c: JClass) {}
#[no_mangle]
pub extern "system" fn Java_sun_awt_UNIXToolkit_check_1gtk(
    _e: JNIEnv,
    _c: JClass,
    _v: jint,
) -> jboolean {
    JNI_FALSE
}
#[no_mangle]
pub extern "system" fn Java_sun_awt_UNIXToolkit_get_1gtk_1version(_e: JNIEnv, _c: JClass) -> jint {
    1
}
#[no_mangle]
pub extern "system" fn Java_sun_awt_UNIXToolkit_load_1gtk(
    _e: JNIEnv,
    _c: JClass,
    _v: jint,
    _b: jboolean,
) -> jboolean {
    JNI_FALSE
}
#[no_mangle]
pub extern "system" fn Java_sun_awt_UNIXToolkit_unload_1gtk(
    _e: JNIEnv,
    _c: JClass,
) -> jboolean {
    JNI_FALSE
}
