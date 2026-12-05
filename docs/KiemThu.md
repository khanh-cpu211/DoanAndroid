# Kiểm thử MyMusicApp

## Chuẩn bị Firebase (làm 1 lần)
1. Firebase Console -> Authentication -> bật Email/Password.
2. Firestore Database -> tạo collection `songs`, mỗi document có: `title`, `artist`, `audioUrl`, `coverUrl` (có thể trống), `duration` (ms, có thể 0).
3. Firestore -> Rules: dán nội dung file `firestore.rules` ở thư mục gốc project -> Publish.

## Unit test
`./gradlew test` -> TimeUtilTest, SongTest (9 test).

## Kiểm thử thủ công

| # | Thao tác | Kết quả mong đợi |
|---|----------|------------------|
| 1 | Đăng ký email mới, mật khẩu < 6 ký tự | Báo lỗi ngay ở ô mật khẩu |
| 2 | Đăng ký hợp lệ -> Đăng nhập | Vào màn hình chính, menu tài khoản hiện email |
| 3 | Thoát app, mở lại | Vẫn đăng nhập (giữ phiên) |
| 4 | Tab Trên máy: cấp quyền, bấm 1 bài, "Phát tất cả" | Phát nhạc, mini-player hiện |
| 5 | Bấm Home, tắt màn hình | Nhạc vẫn phát, có thông báo Trước / Phát-Dừng / Sau / Đóng |
| 6 | Bấm nút trên thông báo; bấm Đóng | Đúng hành động; Đóng thì dừng nhạc, ẩn mini-player |
| 7 | Có cuộc gọi / rút tai nghe | Nhạc tự dừng |
| 8 | Tab Trực tuyến có mạng | Vòng xoay rồi danh sách từ Firestore, bấm bài -> phát |
| 9 | Tab Trực tuyến khi bật chế độ máy bay | "Không có kết nối mạng" + Thử lại |
| 10 | Bấm ♥ ở bất kỳ tab nào / ở Player | Tab Thư viện > Yêu thích có bài đó |
| 11 | Thư viện > Playlist: tạo, bấm ⋮ ở bài để thêm, nhấn giữ playlist -> Đổi tên / Xóa | Đúng thao tác, số bài cập nhật |
| 12 | Tìm kiếm (kính lúp) gõ "son tung" không dấu | Lọc đúng ở tab đang mở |
| 13 | Đăng nhập trên máy B cùng tài khoản | Yêu thích + playlist của máy A tự xuất hiện (B8) |
| 14 | Đăng xuất khi đang phát | Nhạc dừng, thông báo biến mất, về màn đăng nhập |

Lưu ý B8: bài "Trên máy" đồng bộ sang máy khác chỉ phát được nếu máy đó cũng có file; bài online thì phát được ở mọi máy.
