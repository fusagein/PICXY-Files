# PICXY Files

Part of the **PICXY Suite** (`System`) — a 100% native minimalist Android file manager crafted with **Kotlin** & **Jetpack Compose**.

## Features
- **Liquid Glass UI** powered by [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) + new PICXY color palette + **Inter** typography (`tnum`) + 100% official **Tabler Icons**
- Real full-storage access (`MANAGE_EXTERNAL_STORAGE`), live `StatFs` storage analyzer & smart category browser (Images, Videos, Audio, Documents, Archives, APKs)
- Interactive Breadcrumb Explorer, Recursive Search, Multi-Select Batch Actions, Copy/Cut/Paste Clipboard, Rename, Create Folder/File, Favorites
- Native **ZIP Compression & Extraction** (with Zip-Slip path safety)
- Built-in **Zoomable Image Viewer**, **Text/Code Viewer & Editor**, and **SHA-256 Hash Inspector**
- Native Open & Share with system apps via `FileProvider` + Complete Settings Control Center

---

## 🎨 Color Palette

| Role | Hex |
| :--- | :--- |
| Main Background | `#080808` |
| Secondary Background | `#151515` |
| Cards & Panels | `#1B1B1B` |
| Inner Surface | `#202020` |
| Primary White | `#F4F4F0` |
| Secondary White | `#EDEDE8` |
| Soft White | `#E3E3DC` |

## 🏗 Architecture
Compose file browser over SAF + scoped storage; security-critical path handling isolated in `FileSecurity` (unit-tested).

## 🔐 Permissions
- `None (no sensitive permissions)`

All permissions are requested at runtime with an explanation; nothing is uploaded — every operation is local to the device.

## ✅ Testing
- `./gradlew testDebugUnitTest` — path traversal & file security rules — pure JVM, no device needed.
- CI on every push: debug + release assemble, `bundleRelease`, non-blocking osv-scanner dependency report, and SHA-256 checksums published with the GitHub release.

## Liquid Glass UI

Finder-like identity: **dense file lists stay solid**; toolbar, dialogs and overlays are liquid glass.

- Shared design system in `ui/theme/` (`PicxyColors`, `PicxyTypography`, `PicxyShapes`, `PicxyDimensions`, `PicxyMotion`) and `ui/glass/PicxyGlass.kt` (`GlassSurface`, `GlassButton` variants, `GlassIconButton`, `GlassToggle`, `GlassChip`, `GlassProgress`, `GlassToolbar`, `GlassTabBar`, `GlassDialog`, `glassSheet`, `GlassScrim`).
- Real backdrop rendering via [Kyant0/AndroidLiquidGlass `backdrop` 1.0.0](https://github.com/Kyant0/AndroidLiquidGlass): one `rememberLayerBackdrop` host per activity, `drawBackdrop { vibrancy + blur + lens }` in every glass component — no fake translucency, no generic blur rectangles.
- Every control keeps a **functional opaque fallback** when no backdrop is present; 48dp touch targets, TalkBack roles, reduced-motion springs.
- Monochrome 9-hex palette, Inter typeface, Tabler Outline icons only (see `STANDARDS.md` in the suite).

## License

Licensed under the [GNU General Public License v3.0](LICENSE) — see [LICENSE](LICENSE) for the full text.
