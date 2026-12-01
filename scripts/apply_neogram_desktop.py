#!/usr/bin/env python3
"""
Apply 100% Authentic Neogram Desktop Overlay, MTProto Hooks, Liquid Glass UI,
Exo 2 Bold Ukrainian Font, Obsidian-White Icons, and Rust Tauri v2 Laptop Optimizations
onto a clean checkout of Ajaxy/telegram-tt (Telegram 13.0.2 + Tauri v2).
"""
import json
import os
import re
import shutil
import sys


def patch_once(root: str, rel: str, target: str, replacement: str, required: bool = True, label: str = ""):
    p = os.path.join(root, rel)
    with open(p, "r", encoding="utf-8") as f:
        text = f.read()
    if replacement in text:
        print(f"  [SKIP] {label or rel} (already applied)")
        return
    if target not in text:
        msg = f"  [FAIL] Target not found in {rel} ({label})"
        if required:
            raise RuntimeError(msg)
        print(msg)
        return
    text = text.replace(target, replacement, 1)
    with open(p, "w", encoding="utf-8") as f:
        f.write(text)
    print(f"  [OK] {label or rel}")


def main():
    if len(sys.argv) < 3:
        print("Usage: apply_neogram_desktop.py <neogram_repo_dir> <telegram_tt_dir>")
        sys.exit(1)

    neo_root = os.path.abspath(sys.argv[1])
    tt_root = os.path.abspath(sys.argv[2])

    print("=== 1. Copying Exo 2 Ukrainian Fonts & Neogram Desktop UI Engine ===")
    src_fonts = os.path.join(neo_root, "overlay", "TMessagesProj", "src", "main", "assets", "fonts")
    dst_fonts = os.path.join(tt_root, "public", "fonts")
    os.makedirs(dst_fonts, exist_ok=True)
    for fn in os.listdir(src_fonts):
        if fn.endswith(".ttf"):
            shutil.copy2(os.path.join(src_fonts, fn), os.path.join(dst_fonts, fn))
            print(f"  [FONT] {fn}")

    src_web = os.path.join(neo_root, "desktop", "neogram-web")
    dst_web = os.path.join(tt_root, "public", "neogram")
    os.makedirs(dst_web, exist_ok=True)
    for fn in ("neogram_desktop.css", "neogram_desktop.js"):
        shutil.copy2(os.path.join(src_web, fn), os.path.join(dst_web, fn))
        print(f"  [WEB] {fn}")

    # Copy generated Obsidian-White icons into tauri/icons AND public/
    tauri_icons = os.path.join(tt_root, "tauri", "icons")
    if os.path.isfile(os.path.join(tauri_icons, "icon.ico")):
        shutil.copy2(os.path.join(tauri_icons, "icon.ico"), os.path.join(tt_root, "public", "favicon.ico"))
    if os.path.isfile(os.path.join(tauri_icons, "icon.png")):
        for dst_name in ("icon-192x192.png", "icon-512x512.png", "apple-touch-icon.png"):
            dst_p = os.path.join(tt_root, "public", dst_name)
            if os.path.exists(dst_p):
                shutil.copy2(os.path.join(tauri_icons, "icon.png"), dst_p)

    print("=== 2. Writing .env with Telegram API Credentials & Neogram Branding ===")
    app_id = os.environ.get("NEOGRAM_APP_ID") or "34710776"
    app_hash = os.environ.get("NEOGRAM_APP_HASH") or "95246192dbd8a64e3a6242a00119b547"
    with open(os.path.join(tt_root, ".env"), "w", encoding="utf-8") as f:
        f.write(
            f"APP_ENV=production\n"
            f"APP_TITLE=Neogram\n"
            f"TELEGRAM_API_ID={app_id}\n"
            f"TELEGRAM_API_HASH={app_hash}\n"
        )
    print("  [OK] .env configured")

    print("=== 3. Injecting Neogram Liquid Glass CSS/JS & Branding into index.html ===")
    idx_path = os.path.join(tt_root, "index.html")
    with open(idx_path, "r", encoding="utf-8") as f:
        html = f.read()
    html = html.replace('class="notranslate initial"', 'class="notranslate initial theme-dark neo-active neo-glass neo-font"')
    html = html.replace("Telegram Web", "Neogram")
    html = html.replace("%TG_APP_TITLE%", "Neogram")
    html = html.replace('<meta name="theme-color" content="#ffffff">', '<meta name="theme-color" content="#050608">')
    inject_head = (
        '  <link rel="stylesheet" href="./neogram/neogram_desktop.css">\n'
        '  <script defer src="./neogram/neogram_desktop.js"></script>\n'
        "</head>"
    )
    if "./neogram/neogram_desktop.css" not in html:
        html = html.replace("</head>", inject_head, 1)
    with open(idx_path, "w", encoding="utf-8") as f:
        f.write(html)
    print("  [OK] index.html patched")

    print("=== 4. Patching Real MTProto Ghost Mode & AdBlock in client.ts ===")
    ghost_helper = """
// --- Neogram Desktop v7 Real MTProto 3-Mode Ghost Mode & AdBlock Engine ---
const neogramWorkerCfg = {
  ghostModeLevel: 0,
  ghostMode: false,
  ghostHideRead: true,
  ghostHideStories: true,
  ghostHideTyping: true,
  ghostHideOnline: true,
  adBlock: true,
};
const neogramAllowReadOnce = new Map<string, number>();
try {
  if (typeof BroadcastChannel !== 'undefined') {
    const neoBc = new BroadcastChannel('neogram_config');
    neoBc.onmessage = (ev: MessageEvent) => {
      if (ev.data && typeof ev.data === 'object') {
        Object.assign(neogramWorkerCfg, ev.data);
      }
    };
    neoBc.postMessage('NEOGRAM_SYNC_REQ');
  }
} catch {}

function neogramPeerKey(req: any): string {
  const p = req?.peer || req?.channel;
  if (!p) return '';
  return String(p.userId || p.chatId || p.channelId || '');
}

function neogramShouldBlockRequest(request: any): boolean {
  const cls = String(request?.className || '');
  if (neogramWorkerCfg.adBlock && (cls === 'channels.GetSponsoredMessages' || cls === 'messages.GetSponsoredMessages')) {
    return true;
  }
  const lvl = Number(neogramWorkerCfg.ghostModeLevel || (neogramWorkerCfg.ghostMode ? 3 : 0));
  if (lvl === 0) return false;
  if (cls === 'messages.SendMessage' || cls === 'messages.SendMedia' || cls === 'messages.SendMultiMedia' || cls === 'messages.SendReaction') {
    if (lvl === 1) {
      const pk = neogramPeerKey(request);
      if (pk) neogramAllowReadOnce.set(pk, Date.now() + 8000);
    }
    return false;
  }
  if (cls === 'messages.ReadHistory' || cls === 'channels.ReadHistory' || cls === 'messages.ReadMessageContents' || cls === 'messages.ReadDiscussion') {
    if (lvl === 1) {
      const pk = neogramPeerKey(request);
      if (pk && (neogramAllowReadOnce.get(pk) || 0) > Date.now()) return false;
    }
    return true;
  }
  if ((lvl >= 2 || neogramWorkerCfg.ghostHideStories) && cls === 'stories.ReadStories') return true;
  if ((lvl >= 2 || neogramWorkerCfg.ghostHideTyping) && cls === 'messages.SetTyping') return true;
  if ((lvl === 3 || neogramWorkerCfg.ghostHideOnline) && cls === 'account.UpdateStatus' && !request?.offline) return true;
  return false;
}
// --- End Neogram MTProto Engine ---

export async function invokeRequest<T extends GramJs.AnyRequest>("""

    patch_once(
        tt_root,
        "src/api/gramjs/methods/client.ts",
        "export async function invokeRequest<T extends GramJs.AnyRequest>(",
        ghost_helper,
        required=True,
        label="client.ts Neogram Ghost Mode & AdBlock helpers",
    )
    patch_once(
        tt_root,
        "src/api/gramjs/methods/client.ts",
        "    if (DEBUG) {\n      log('INVOKE', request.className);\n    }",
        "    if (neogramShouldBlockRequest(request)) {\n"
        "      return (shouldReturnTrue ? true : undefined) as any;\n"
        "    }\n"
        "    if (DEBUG) {\n"
        "      log('INVOKE', request.className);\n"
        "    }",
        required=True,
        label="client.ts MTProto request interception",
    )

    print("=== 5. Patching Real MTProto Anti-Delete & Edit History in apiUpdaters/messages.ts ===")
    patch_once(
        tt_root,
        "src/global/actions/apiUpdaters/messages.ts",
        "      if (hasRichMessageEdit || hasContentChanged) {\n"
        "        global = clearMessageTranslation(global, chatId, id);\n"
        "        global = clearMessageSummary(global, chatId, id);\n"
        "      }",
        "      if (hasRichMessageEdit || hasContentChanged) {\n"
        "        try {\n"
        "          const oldTxt = currentMessage.content?.text?.text;\n"
        "          const newTxt = message.content?.text?.text;\n"
        "          if (oldTxt && newTxt && oldTxt !== newTxt) {\n"
        "            const chatTitle = selectChat(global, chatId)?.title || chatId;\n"
        "            (self as any).__neogramOnEdit?.(chatId, id, oldTxt, newTxt, chatTitle);\n"
        "          }\n"
        "        } catch {}\n"
        "        global = clearMessageTranslation(global, chatId, id);\n"
        "        global = clearMessageSummary(global, chatId, id);\n"
        "      }",
        required=True,
        label="messages.ts Edit History Vault capture",
    )
    patch_once(
        tt_root,
        "src/global/actions/apiUpdaters/messages.ts",
        "    case 'deleteMessages': {\n"
        "      const { ids, chatId } = update;\n\n"
        "      deleteMessages(global, chatId, ids, actions);\n"
        "      break;\n"
        "    }",
        "    case 'deleteMessages': {\n"
        "      const { ids, chatId } = update;\n"
        "      const neoKeep = typeof window !== 'undefined' && (window as any).__neogramShouldKeepDeleted?.();\n"
        "      if (neoKeep && ids && ids.length) {\n"
        "        const badge = (window as any).__neogramBadgeLabel?.() || '🗑 видалено';\n"
        "        const targetChatIds = chatId ? [chatId] : Object.keys(global.messages.byChatId);\n"
        "        let preservedAny = false;\n"
        "        for (const cid of targetChatIds) {\n"
        "          const byId = global.messages.byChatId[cid]?.byId;\n"
        "          if (!byId) continue;\n"
        "          for (const mid of ids) {\n"
        "            const existing = byId[mid];\n"
        "            if (!existing) continue;\n"
        "            preservedAny = true;\n"
        "            const curText = existing.content?.text?.text || '[Медіа / повідомлення]';\n"
        "            if (!curText.startsWith(`[${badge}]`)) {\n"
        "              const chatTitle = selectChat(global, cid)?.title || cid;\n"
        "              (window as any).__neogramOnDelete?.(cid, mid, curText, chatTitle);\n"
        "              global = updateChatMessage(global, cid, mid, {\n"
        "                content: {\n"
        "                  ...existing.content,\n"
        "                  text: {\n"
        "                    ...(existing.content?.text || { entities: [] }),\n"
        "                    text: `[${badge}] ${curText}`,\n"
        "                  },\n"
        "                },\n"
        "              });\n"
        "            }\n"
        "          }\n"
        "        }\n"
        "        if (preservedAny) {\n"
        "          setGlobal(global);\n"
        "          break;\n"
        "        }\n"
        "      }\n"
        "      deleteMessages(global, chatId, ids, actions);\n"
        "      break;\n"
        "    }",
        required=True,
        label="messages.ts Anti-Delete preservation + inline badge + Vault",
    )

    print("=== 5b. Force Pure Dark Theme & Fast Low-CPU Animations in initialState.ts ===")
    patch_once(
        tt_root,
        "src/global/initialState.ts",
        "    theme: 'light',",
        "    theme: 'dark',",
        required=False,
        label="initialState.ts default theme = dark (eliminates green doodle wallpaper!)",
    )
    patch_once(
        tt_root,
        "src/global/initialState.ts",
        "    shouldUseSystemTheme: true,",
        "    shouldUseSystemTheme: false,",
        required=False,
        label="initialState.ts disable light system theme override",
    )
    patch_once(
        tt_root,
        "src/global/initialState.ts",
        "    animationLevel: PREFERS_REDUCED_MOTION ? ANIMATION_LEVEL_MIN : ANIMATION_LEVEL_DEFAULT,",
        "    animationLevel: ANIMATION_LEVEL_MIN,",
        required=False,
        label="initialState.ts low-CPU fast laptop animations by default",
    )

    print("=== 6. Patching Rust Tauri v2 Config, Cargo.toml & Laptop RAM/Power Engine ===")
    # 6a. tauri/tauri.conf.json
    tconf_path = os.path.join(tt_root, "tauri", "tauri.conf.json")
    with open(tconf_path, "r", encoding="utf-8") as f:
        tconf = json.load(f)
    tconf["productName"] = "Neogram"
    tconf["identifier"] = "com.neogram.desktop"
    tconf["build"]["frontendDist"] = "../dist"
    tconf["bundle"]["copyright"] = "Neogram"
    tconf["bundle"]["shortDescription"] = "Neogram — Liquid Glass Telegram Desktop"
    tconf["bundle"]["longDescription"] = (
        "Open-source Liquid Glass Telegram client for Windows 10/11 and Linux Mint "
        "with Ghost Mode, Anti-Delete Vault, Exo 2 font, and laptop RAM/battery optimization."
    )
    tconf["bundle"]["targets"] = ["nsis", "deb", "appimage"]
    tconf["bundle"]["icon"] = [
        "icons/32x32.png",
        "icons/128x128.png",
        "icons/128x128@2x.png",
        "icons/icon.ico",
        "icons/icon.png",
    ]
    with open(tconf_path, "w", encoding="utf-8") as f:
        json.dump(tconf, f, indent=2)
    print("  [OK] tauri/tauri.conf.json configured for standalone Neogram Desktop")

    # 6b. tauri/Cargo.toml (ensure compatibility with current Rust stable)
    cargo_path = os.path.join(tt_root, "tauri", "Cargo.toml")
    with open(cargo_path, "r", encoding="utf-8") as f:
        cargo = f.read()
    cargo = cargo.replace('name = "telegram_air"', 'name = "neogram_desktop"')
    cargo = cargo.replace('description = "Telegram Air"', 'description = "Neogram Desktop"')
    cargo = re.sub(r'^rust-version\s*=.*\n', '', cargo, flags=re.MULTILINE)
    with open(cargo_path, "w", encoding="utf-8") as f:
        f.write(cargo)
    print("  [OK] tauri/Cargo.toml updated")

    # 6c. tauri/src/lib.rs — load bundled ../dist (index.html), Neogram window title, fix tray focus, native RAM Trimmer!
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        '  None => "Telegram Air",',
        '  None => "Neogram",',
        required=True,
        label="lib.rs DEFAULT_WINDOW_TITLE = Neogram",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "        let window = active_windows.values().next().unwrap();\n"
        "        window.set_focus().unwrap_or_default();",
        "        let window = active_windows.values().next().unwrap();\n"
        "        window.show().unwrap_or_default();\n"
        "        window.unminimize().unwrap_or_default();\n"
        "        window.set_focus().unwrap_or_default();",
        required=True,
        label="lib.rs single_instance ALWAYS show + unminimize + focus hidden window!",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "fn set_window_title(window: tauri::WebviewWindow, title: String) {\n"
        "  if let Ok(mut states) = WINDOW_STATES.lock() {\n"
        "    if let Some(state) = states.get_mut(window.label()) {\n"
        "      state.title = title.clone();\n"
        "      if !state.is_overlay {\n"
        "        window.set_title(&title).unwrap_or_default();\n"
        "      }\n"
        "    }\n"
        "  }\n"
        "}",
        "fn set_window_title(window: tauri::WebviewWindow, title: String) {\n"
        "  let clean = title.replace(\"Telegram Air\", \"Neogram\").replace(\"Telegram Web\", \"Neogram\");\n"
        "  if let Ok(mut states) = WINDOW_STATES.lock() {\n"
        "    if let Some(state) = states.get_mut(window.label()) {\n"
        "      state.title = clean.clone();\n"
        "      if !state.is_overlay {\n"
        "        window.set_title(&clean).unwrap_or_default();\n"
        "      }\n"
        "    }\n"
        "  }\n"
        "}",
        required=True,
        label="lib.rs enforce Neogram window title (never Telegram Air!)",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "        #[cfg(not(target_os = \"macos\"))]\n"
        "        window.hide().unwrap_or_default();\n"
        "        api.prevent_close();",
        "        #[cfg(not(target_os = \"macos\"))]\n"
        "        { neogram_trim_ram_internal(); window.app_handle().exit(0); }",
        required=True,
        label="lib.rs Close X exits cleanly on Windows/Linux (Boss Key Ctrl+Alt+H hides to tray!)",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "    set_menu_translations\n  ]);",
        "    set_menu_translations,\n"
        "    neogram_trim_ram,\n"
        "    neogram_get_laptop_info,\n"
        "    neogram_boss_hide\n  ]);",
        required=True,
        label="lib.rs register Neogram Rust laptop commands",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "pub(crate) fn open_new_window(\n"
        "  app: tauri::AppHandle,\n"
        "  url: String,\n"
        ") -> Result<tauri::WebviewWindow, String> {\n"
        "  let base_url = Url::parse(BASE_URL).map_err(|err| format!(\"Invalid base URL: {err}\"))?;\n"
        "  let url = resolve_app_url(&url, &base_url).ok_or_else(|| format!(\"Disallowed app URL: {url}\"))?;\n"
        "  let window_label = Uuid::new_v4().to_string();\n"
        "  let new_window_builder = tauri::WebviewWindowBuilder::new(\n"
        "    &app,\n"
        "    window_label.clone(),\n"
        "    tauri::WebviewUrl::App(url.to_string().into()),\n"
        "  )\n"
        "  .additional_browser_args(\"--autoplay-policy=no-user-gesture-required\")",
        "pub(crate) fn open_new_window(\n"
        "  app: tauri::AppHandle,\n"
        "  _url: String,\n"
        ") -> Result<tauri::WebviewWindow, String> {\n"
        "  let window_label = Uuid::new_v4().to_string();\n"
        "  let new_window_builder = tauri::WebviewWindowBuilder::new(\n"
        "    &app,\n"
        "    window_label.clone(),\n"
        "    tauri::WebviewUrl::App(\"index.html\".into()),\n"
        "  )\n"
        "  .additional_browser_args(\"--autoplay-policy=no-user-gesture-required --js-flags=--max-old-space-size=512\")",
        required=True,
        label="lib.rs load standalone bundled index.html + low-RAM browser flags",
    )
    patch_once(
        tt_root,
        "tauri/src/lib.rs",
        "  .on_navigation(move |url| is_allowed_app_url(url, &base_url))",
        "  .on_navigation(move |url| {\n"
        "    matches!(url.scheme(), \"tauri\" | \"http\" | \"https\")\n"
        "      && (url.host_str() == Some(\"tauri.localhost\") || url.scheme() == \"tauri\")\n"
        "  })",
        required=True,
        label="lib.rs allow bundled Tauri app origin navigation",
    )

    # Append native Rust laptop RAM trimmer + battery info + Boss Key commands at bottom of lib.rs
    rust_commands = """
// --- Neogram Desktop Native Rust Laptop Optimizations ---
#[cfg(target_os = "windows")]
#[link(name = "psapi")]
unsafe extern "system" {
  fn EmptyWorkingSet(hProcess: *mut core::ffi::c_void) -> i32;
}

#[cfg(target_os = "windows")]
#[link(name = "kernel32")]
unsafe extern "system" {
  fn GetCurrentProcess() -> *mut core::ffi::c_void;
}

fn neogram_trim_ram_internal() {
  #[cfg(target_os = "windows")]
  unsafe {
    let h = GetCurrentProcess();
    let _ = EmptyWorkingSet(h);
  }
}

#[tauri::command]
fn neogram_trim_ram() -> bool {
  neogram_trim_ram_internal();
  true
}

#[tauri::command]
fn neogram_boss_hide(window: tauri::WebviewWindow) {
  let _ = window.hide();
  neogram_trim_ram_internal();
}

#[tauri::command]
fn neogram_get_laptop_info() -> String {
  let cores = std::thread::available_parallelism().map(|n| n.get()).unwrap_or(4);
  let os = if cfg!(target_os = "windows") {
    "Windows 10/11"
  } else if cfg!(target_os = "linux") {
    "Linux Mint / Desktop"
  } else {
    "Desktop"
  };
  #[cfg(target_os = "linux")]
  let power = {
    let mut on_bat = false;
    if let Ok(entries) = std::fs::read_dir("/sys/class/power_supply") {
      for e in entries.flatten() {
        let name = e.file_name();
        if name.to_string_lossy().starts_with("BAT") {
          if let Ok(st) = std::fs::read_to_string(e.path().join("status")) {
            if st.trim() == "Discharging" {
              on_bat = true;
            }
          }
        }
      }
    }
    if on_bat { "Від батареї (Eco)" } else { "Від мережі" }
  };
  #[cfg(not(target_os = "linux"))]
  let power = "Оптимізовано";
  format!("{os} · {cores} потоків · {power}")
}
"""
    lib_rs = os.path.join(tt_root, "tauri", "src", "lib.rs")
    with open(lib_rs, "r", encoding="utf-8") as f:
        lib_txt = f.read()
    if "fn neogram_trim_ram()" not in lib_txt:
        with open(lib_rs, "a", encoding="utf-8") as f:
            f.write("\n" + rust_commands)
        print("  [OK] lib.rs appended native Rust laptop RAM trimmer & commands")

    # 6d. Fix Linux build in upstream tauri/src/tray/badge.rs (set_overlay_icon is Windows-only in Tauri v2!)
    badge_rs = os.path.join(tt_root, "tauri", "src", "tray", "badge.rs")
    if os.path.isfile(badge_rs):
        with open(badge_rs, "r", encoding="utf-8") as f:
            btxt = f.read()
        if "set_overlay_icon" in btxt and '#[cfg(target_os = "windows")]' not in btxt:
            btxt = re.sub(
                r'([ \t]*)(window\.set_overlay_icon\([^\n]+\);)',
                r'\1#[cfg(target_os = "windows")]\n\1\2',
                btxt,
            )
            with open(badge_rs, "w", encoding="utf-8") as f:
                f.write(btxt)
            print("  [OK] tauri/src/tray/badge.rs gated Windows-only set_overlay_icon for Linux Mint")

    # 6e. Replace "Telegram Air" text in tray tooltip if present
    for root_dir, _, files in os.walk(os.path.join(tt_root, "tauri", "src")):
        for fn in files:
            if fn.endswith(".rs"):
                fp = os.path.join(root_dir, fn)
                with open(fp, "r", encoding="utf-8") as f:
                    s = f.read()
                if "Telegram Air" in s:
                    s = s.replace("Telegram Air", "Neogram")
                    with open(fp, "w", encoding="utf-8") as f:
                        f.write(s)
                    print(f"  [BRAND] Rebranded {fn} -> Neogram")

    # 6e. Ensure Tauri capability allows local windows
    cap_path = os.path.join(tt_root, "tauri", "capabilities", "default.json")
    if os.path.isfile(cap_path):
        with open(cap_path, "r", encoding="utf-8") as f:
            cap = json.load(f)
        cap["local"] = True
        with open(cap_path, "w", encoding="utf-8") as f:
            json.dump(cap, f, indent=2)
        print("  [OK] tauri/capabilities/default.json enabled local IPC")

    print("=== Neogram Desktop Overlay & Tauri v2 Patches Complete! ===")


if __name__ == "__main__":
    main()
