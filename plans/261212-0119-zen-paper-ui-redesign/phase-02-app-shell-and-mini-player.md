# Phase 2 — Khung app và mini player

## Context
- DESIGN.md → Khung chung: Điều hướng, Mini player, Banner cập nhật.
- Code: [AppNavHost.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/navigation/AppNavHost.kt) (304 dòng, `TopLevelRoute` đang là Browser · Library · Settings, `startDestination = Browser`), [MiniPlayerBar.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/player/MiniPlayerBar.kt), [UpdateBanner.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/update/UpdateBanner.kt).

## Overview
Priority cao. Đổi thứ tự tab thành **Thư viện · Trình duyệt · Cài đặt**, mở app vào Thư viện, vẽ lại thanh tab và mini player theo spec. Version: PATCH (chức năng đổi chỗ, không thêm khả năng).

## Requirements
- Thanh tab: cao 80 dp, nền `surfaceContainerLow`, hairline `outlineVariant` ở trên; tab chọn: viên thuốc 56×30 dp `primaryContainer` sau icon `primary`, nhãn đậm. Đổi tab giữ state (đã có `saveState/restoreState`).
- `startDestination = Library`. Các luồng đang nhảy sang Trình duyệt vẫn chạy: mở link từ ngoài (intent/share), "Mở trình duyệt" từ thư viện, mở lại trang chương từ màn đọc.
- Mini player: cao 64 dp, nền `secondaryContainer`, không `tonalElevation`; vạch tiến độ 2 dp `primary` ở mép trên; tên chương 1 dòng đậm; dòng phụ "Câu x/y · <nguồn giọng>" (lỗi thì chữ `error`); nút Phát/Tạm dừng tròn 48 dp `primary`; chạm cả hàng mở màn đọc. Không hiện ở màn đọc (đã đúng).
- Banner cập nhật cùng chỗ mini player, giữ nút Text "Ẩn" + Tonal "Cài đặt"; kiểm tra lại câu chữ dialog cập nhật theo DESIGN.md.
- Auto-hide khi cuộn ở Trình duyệt giữ nguyên.

## Related code files
- Sửa: `ui/navigation/AppNavHost.kt` → tách thành `AppNavHost.kt` (graph) + `AppBottomBars.kt` (TabBar, MiniPlayer, banner, auto-hide) + `TopLevelRoute.kt`.
- Sửa: `ui/player/MiniPlayerBar.kt`, `ui/player/PlayPauseButton.kt` (tham số kích thước 48/64 dp), `ui/theme/ZenPaperDimens.kt` (`TabBarHeight 80`, `TabIndicatorWidth 56`, `TabIndicatorHeight 30`, `MiniPlayerHeight 64`, `ProgressLineThin 2`).
- Cần biết nguồn giọng cho dòng phụ: lấy từ `PlaybackUiState` hoặc `SpeechSettings` qua `ReaderViewModel` (đọc trước khi sửa, không thêm state trùng).
- `res/values/strings.xml` (`mini_player_position`: "Câu %1$d/%2$d · %3$s").

## Implementation steps
1. Tách `AppNavHost.kt` như trên, không đổi hành vi; build.
2. Đổi thứ tự enum + `startDestination`; rà mọi chỗ `navigateToTab(Browser)` và xử lý intent mở URL (PendingPageRequest) để chắc vẫn sang Trình duyệt.
3. `NavigationBar` → giữ `NavigationBarItem` nhưng set `colors(indicatorColor = primaryContainer, selectedIconColor = primary)`, `containerColor = surfaceContainerLow`, `tonalElevation = 0`, chiều cao 80 dp, thêm `HorizontalDivider` hairline ở trên. Nhãn đậm khi chọn.
4. Viết lại `MiniPlayerBar` theo spec.
5. DESIGN.md, changelog, version.

## Todo
- [ ] Tách AppNavHost
- [ ] Thứ tự tab + mở vào Thư viện, giữ luồng mở link
- [ ] Thanh tab theo spec
- [ ] Mini player theo spec
- [ ] DESIGN.md, changelog, version

## Success criteria
- Mở app nguội → Thư viện. Share một URL vào app → Trình duyệt mở URL đó.
- Đang phát, sang tab khác → mini player 64 dp trên thanh tab, dòng phụ có nguồn giọng.
- Back ở tab gốc thoát app như trước (không quay về tab khác).

## Risk
- Đổi start destination làm back stack khác: back từ Trình duyệt giờ về Thư viện. Chấp nhận (đúng mô hình tab), ghi changelog.
- WebView đang giữ trong `rememberBrowserWebView` ở cấp NavHost — không để việc tách file đổi chỗ khởi tạo (sẽ reload trang).

## Security
Không có.

## Next
Phase 3 dùng start screen mới (Thư viện) làm màn đầu tiên người dùng thấy.
