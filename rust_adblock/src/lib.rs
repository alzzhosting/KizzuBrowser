use std::ffi::CStr;
use std::os::raw::c_char;

const BLOCKED_DOMAINS: &[&str] = &[
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "ads.pubmatic.com",
    "popads.net",
    "propellerads.com",
    "adnxs.com",
    "taboola.com",
    "outbrain.com",
    "unityads.unity3d.com",
    "applovin.com",
    "facebook.com/tr",
];

#[no_mangle]
pub extern "C" fn rust_is_ad_url(url_ptr: *const c_char) -> i32 {
    if url_ptr.is_null() {
        return 0;
    }
    let c_str = unsafe { CStr::from_ptr(url_ptr) };
    let url = match c_str.to_str() {
        Ok(s) => s.to_lowercase(),
        Err(_) => return 0,
    };

    for domain in BLOCKED_DOMAINS {
        if url.contains(domain) {
            return 1; // Blokir
        }
    }
    0 // Izinkan
}
