(() => {
  const button = document.getElementById('language-switch');
  const storageKey = 'ute-language';
  const dictionary = {
    'Duyệt sản phẩm': 'Review products', 'Duyệt nâng quyền': 'Review role requests',
    'UTECommerce, trang chủ': 'UTECommerce, home',
    'Khám phá': 'Explore', 'Bán sản phẩm': 'Sell products',
    'Tìm kiếm sản phẩm...': 'Search products...', 'Tìm kiếm': 'Search',
    'Giỏ hàng': 'Cart', 'Đăng nhập': 'Log in', 'Đăng ký': 'Sign up',
    'Mở thông tin tài khoản': 'Open account menu', 'Tài khoản': 'Account',
    'Tài khoản UTECommerce': 'UTECommerce account', 'Hồ sơ': 'Profile',
    'Yêu thích': 'Wishlist', 'Đơn mua': 'Orders', 'License': 'Licenses',
    'Vai trò': 'Roles', 'Sản phẩm của tôi': 'My products', 'Ví tác giả': 'Creator wallet',
    'Kiểm duyệt sản phẩm': 'Product moderation', 'Duyệt vai trò': 'Review roles',
    'Danh mục quản trị': 'Manage categories', 'Dashboard': 'Dashboard',
    'Quản lý license': 'Manage licenses', 'Yêu cầu rút tiền': 'Withdrawal requests',
    'Đăng xuất': 'Log out', 'TÀI KHOẢN': 'ACCOUNT', 'Hồ sơ cá nhân': 'My profile',
    'Email': 'Email', 'Họ và tên': 'Full name', 'Số điện thoại': 'Phone number',
    'Lưu hồ sơ': 'Save profile', 'Đã cập nhật hồ sơ.': 'Profile updated.',
    'Chào mừng đã trở lại': 'Welcome back', 'Chào mừng trở lại': 'Welcome back',
    'Tham gia UTECommerce': 'Join UTECommerce', 'Tham gia UTEcommerce': 'Join UTECommerce',
    'Mật khẩu': 'Password', 'Quên mật khẩu?': 'Forgot password?',
    'Chưa có tài khoản?': 'New to UTECommerce?', 'Đã có tài khoản?': 'Already have an account?',
    'Tạo tài khoản': 'Create account', 'Xác nhận mật khẩu': 'Confirm password',
    'Quay lại': 'Back', 'Quay lại cửa hàng': 'Back to store',
    'Tạo & Sở hữu Sản phẩm Số Đáng Tự Hào.': 'Create and own digital products with confidence.',
    'SÀN TÀI NGUYÊN SỐ': 'DIGITAL MARKETPLACE',
    'Khám phá Marketplace': 'Explore the marketplace', 'Khám phá Marketplace →': 'Explore the marketplace →',
    'Mua một lần, nhận license vĩnh viễn, tải an toàn.': 'Buy once, get a lifetime license, and download securely.',
    'HƯỚNG DẪN MUA HÀNG': 'PURCHASE GUIDE', 'Quy trình mua hàng': 'Purchase process',
    'Lấy ngay': 'Get it now', 'Khám phá ngay thôi': 'Explore now', 'Thêm': 'Add',
    'Quay lại đăng nhập': 'Back to login', 'Quay lại đơn mua': 'Back to orders',
    'Thanh toán SePay / QR': 'SePay / QR payments', 'Tải file an toàn': 'Secure downloads',
    'License rõ ràng': 'Clear licensing', 'Khám phá sản phẩm số': 'Explore digital products',
    'Sản phẩm nổi bật': 'Featured products', 'Tất cả': 'All', 'Mới nhất': 'Newest',
    'Giá thấp đến cao': 'Price: low to high', 'Giá cao đến thấp': 'Price: high to low',
    'Lọc': 'Filter', 'Danh mục': 'Category', 'Danh mục sản phẩm': 'Product categories',
    'Source Code': 'Source Code', 'UI Kit': 'UI Kit', 'Template': 'Template',
    'Thêm vào giỏ': 'Add to cart', 'Mua ngay': 'Buy now', 'Miễn phí': 'Free',
    'Đã thêm sản phẩm vào giỏ.': 'Product added to cart.',
    'Giỏ hàng của bạn': 'Your cart', 'Giỏ hàng đang trống': 'Your cart is empty',
    'Tiếp tục mua sắm': 'Continue shopping', 'Chọn sản phẩm': 'Select products',
    'Thanh toán': 'Checkout', 'Thông tin đơn hàng': 'Order details', 'Tổng cộng': 'Total',
    'Đơn hàng': 'Order', 'Mã đơn': 'Order number', 'Trạng thái': 'Status',
    'Chờ thanh toán': 'Awaiting payment', 'Đã thanh toán': 'Paid', 'Đã hủy': 'Cancelled',
    'Thanh toán thành công': 'Payment successful', 'Đang chờ thanh toán': 'Waiting for payment',
    'Quét mã QR để thanh toán': 'Scan the QR code to pay', 'Mở đơn hàng': 'Open order',
    'Đơn mua của tôi': 'My orders', 'Lịch sử mua hàng': 'Purchase history',
    'License của tôi': 'My licenses', 'Tải xuống': 'Download', 'Tải file': 'Download file',
    'Ví tác giả': 'Creator wallet', 'Số dư khả dụng': 'Available balance',
    'Rút tiền': 'Withdraw funds', 'Lịch sử giao dịch': 'Transaction history',
    'Sản phẩm của bạn': 'Your products', 'Thêm sản phẩm': 'Add product',
    'Tên sản phẩm': 'Product name', 'Mô tả': 'Description', 'Giá': 'Price',
    'Tạo sản phẩm': 'Create product', 'Cập nhật': 'Update', 'Lưu thay đổi': 'Save changes',
    'Chờ duyệt': 'Pending review', 'Đã duyệt': 'Approved', 'Từ chối': 'Rejected',
    'Quản trị': 'Administration', 'Người dùng': 'Users', 'Lưu danh mục': 'Save category',
    'Tìm kiếm...': 'Search...', 'Xem chi tiết': 'View details', 'Chi tiết': 'Details',
    'Không tìm thấy sản phẩm phù hợp.': 'No matching products found.',
    'Bạn chưa có đơn hàng nào.': 'You do not have any orders yet.',
    'Bạn chưa có license nào.': 'You do not have any licenses yet.',
    'Cần đăng nhập để tiếp tục.': 'Please log in to continue.',
    'Bước tiếp theo': 'Next step', 'Thông tin thanh toán': 'Payment information',
    'Số tiền': 'Amount', 'Sao chép': 'Copy', 'Hủy đơn': 'Cancel order',
    'Đã hết hạn': 'Expired', 'Còn lại': 'Time remaining', 'Làm mới': 'Refresh'
  };

  Object.assign(dictionary, {
    'Khám phá': 'Explore', 'Bán sản phẩm': 'Sell products', 'Duyệt sản phẩm': 'Review products',
    'Duyệt nâng quyền': 'Review role requests', 'Duyệt vai trò': 'Review roles', 'Quản lý tài khoản': 'Manage accounts',
    'Quản lý sản phẩm': 'Manage products', 'Quản lý license': 'Manage licenses', 'Yêu cầu rút tiền': 'Withdrawal requests',
    'Tài khoản UTECommerce': 'Account', 'Mở thông tin tài khoản': 'Open account menu', 'Hồ sơ': 'Profile',
    'Đơn mua': 'Orders', 'Vai trò': 'Roles', 'Đăng xuất': 'Log out', 'Đăng nhập': 'Log in', 'Đăng ký': 'Sign up',
    'Tạo tài khoản': 'Create account', 'Đăng ký ngay': 'Sign up now', 'Quên mật khẩu?': 'Forgot password?',
    'Email đăng ký': 'Account email', 'Họ tên': 'Full name', 'Họ và tên': 'Full name', 'Số điện thoại': 'Phone number',
    'Lưu hồ sơ': 'Save profile', 'Chưa có': 'Not added yet', 'Chưa có số điện thoại': 'Add a phone number',
    'Đã cập nhật hồ sơ.': 'Profile updated.', 'Thêm': 'Add', 'Lưu': 'Save', 'Bỏ': 'Remove', 'Bỏ lưu': 'Remove from wishlist',
    'Yêu thích': 'Wishlist', 'Sản phẩm yêu thích': 'Wishlist', 'Sản phẩm của tôi': 'My products', 'Ví tác giả': 'Creator wallet',
    'Affiliate': 'Affiliate', 'Link giới thiệu': 'Referral link', 'Tạo link': 'Create link', 'Tạo link sản phẩm': 'Create product link',
    'Giỏ hàng': 'Cart', 'Giỏ hàng đang trống': 'Your cart is empty', 'Khám phá ngay thôi': 'Explore now',
    'Chọn sản phẩm muốn thanh toán. Các sản phẩm chưa chọn sẽ ở lại trong giỏ hàng.': 'Select the products to pay for. Unselected products will stay in your cart.',
    'Tổng sản phẩm đã chọn': 'Selected items total', 'Tổng cộng': 'Total', 'Tổng thanh toán': 'Order total',
    'Mua sản phẩm đã chọn': 'Buy selected products', 'Thanh toán': 'Pay', 'Thanh toán bằng QR SePay': 'Pay with SePay QR',
    'Thanh toán SePay': 'SePay payment', 'Thanh toán SePay / QR': 'SePay / QR payment', 'Thanh toán QR SePay': 'Pay with SePay QR',
    'Thanh toán qua VNPay': 'Pay with VNPay', 'Thanh toán thật qua VNPay': 'Pay with VNPay', 'Thanh toán qua VNPay Sandbox': 'Pay with VNPay Sandbox',
    'Mua ngay': 'Buy now', 'Thêm vào giỏ': 'Add to cart', 'Lấy ngay': 'Get it now', 'Đăng nhập để mua': 'Log in to buy',
    'Chọn sản phẩm': 'Select products', 'Kiểm tra đơn hàng': 'Review your order',
    'Kiểm tra sản phẩm và tổng tiền trước khi tạo mã QR thanh toán.': 'Review the items and total before creating a payment QR code.',
    'Thông tin đơn hàng': 'Order details', 'Mã đơn': 'Order number', 'Đơn hàng': 'Order', 'Chi tiết đơn': 'Order details',
    'Trạng thái': 'Status', 'Chờ thanh toán': 'Awaiting payment', 'Đã thanh toán': 'Paid', 'Đã hết hạn': 'Expired',
    'Thời hạn thanh toán': 'Payment time limit', 'Thời gian còn lại': 'Time remaining', 'Hoàn tất trong': 'Complete within',
    'Khi hết hạn, đơn sẽ bị hủy và không thể tải sản phẩm.': 'When time runs out, the order is canceled and downloads are disabled.',
    'Đơn hàng đã hết hạn.': 'This order has expired.', 'Tạo đơn mới để thanh toán và nhận quyền tải sản phẩm.': 'Create a new order to pay and access your download.',
    'Đã thanh toán thành công.': 'Payment successful.', 'License tải sản phẩm đã được cấp.': 'Your product license has been issued.',
    'Đơn này vẫn đang chờ thanh toán.': 'This order is still awaiting payment.',
    'Quay lại trang thanh toán để xem mã QR và thời gian còn lại.': 'Return to payment to view the QR code and remaining time.',
    'Tiếp tục thanh toán': 'Continue to payment', 'Mở đơn hàng': 'Open order', 'Mở đơn hàng và tải sản phẩm': 'Open order and download',
    'Sản phẩm': 'Product', 'Tài nguyên số': 'Digital product', 'Phiên bản': 'Version', 'Giá (VND)': 'Price (VND)',
    'Giá tăng dần': 'Price: low to high', 'Giá giảm dần': 'Price: high to low', 'Tên A–Z': 'Name: A–Z', 'Mới nhất': 'Newest',
    'Sắp xếp': 'Sort by', 'Lọc': 'Filter', 'Tất cả': 'All', 'Tất cả danh mục': 'All categories', 'Danh mục': 'Category',
    'Chưa tìm thấy sản phẩm': 'No products found', 'Thử một từ khóa hoặc bộ lọc khác nhé.': 'Try another search term or filter.',
    'Khám phá Marketplace': 'Explore the marketplace', 'Xem sản phẩm': 'View products', 'Xem đơn hàng': 'View order',
    'Xem chi tiết': 'View details', 'Mua an tâm, sở hữu rõ ràng': 'Buy with confidence and clear ownership',
    'Thanh toán được xác nhận tự động': 'Payment is confirmed automatically', 'License rõ ràng': 'Clear licensing',
    'Tải file an toàn': 'Secure downloads', 'Quy trình mua hàng': 'Purchase process', 'HƯỚNG DẪN MUA HÀNG': 'PURCHASE GUIDE',
    'Đồng ý nhận email tiếp thị (tùy chọn)': 'I agree to receive marketing emails (optional)',
    'Email để nhận link': 'Email to receive the download link', 'Gửi link tải miễn phí': 'Send free download link',
    'Gói miễn phí': 'Free package', 'Miễn phí': 'Free', 'Tải ZIP': 'Download ZIP', 'Tải file': 'Download file',
    'Link tải miễn phí': 'Free download link', 'Link tải đã được gửi qua email. Link hết hạn sau 30 phút.': 'The download link was emailed to you and expires in 30 minutes.',
    'SMTP/Mailpit chưa gửi được email. Bạn vẫn có thể tải trực tiếp trong phiên này; token vẫn hết hạn sau 30 phút.': 'Email could not be sent. You can download it now; the link still expires in 30 minutes.',
    'Về cửa hàng': 'Back to store', 'Quay lại': 'Back', 'Quay lại đăng nhập': 'Back to login', 'Quay lại đơn mua': 'Back to orders',
    'Chưa có đơn mua.': 'No orders yet.', 'Chưa có license. Hãy mua một sản phẩm trước.': 'No licenses yet. Buy a product first.',
    'Chưa lưu sản phẩm nào.': 'Your wishlist is empty.', 'Bạn chưa có thông báo.': 'You have no notifications.',
    'Thông báo': 'Notifications', 'Đánh dấu đã đọc': 'Mark as read', 'Mở chi tiết': 'View details',
    'Yêu cầu nâng vai trò': 'Role upgrade request', 'Xin xét duyệt vai trò': 'Request a role', 'Gửi yêu cầu': 'Submit request',
    'Chờ kiểm duyệt': 'Pending review', 'Không có sản phẩm chờ duyệt.': 'No products awaiting review.',
    'Không có yêu cầu chờ duyệt.': 'No requests awaiting review.', 'Duyệt': 'Approve', 'Từ chối': 'Reject',
    'Quản lý danh mục': 'Manage categories', 'Thêm danh mục': 'Add category', 'Lưu danh mục': 'Save category',
    'Tạo sản phẩm': 'Create product', 'Thêm sản phẩm': 'Add product', 'Gửi sản phẩm mới': 'Submit a new product',
    'Tên sản phẩm': 'Product name', 'Tên sản phẩm hoặc email tác giả': 'Product name or author email', 'Mô tả': 'Description',
    'File ZIP': 'ZIP file', 'Link demo (tùy chọn)': 'Demo link (optional)', 'Giá': 'Price', 'Gửi admin duyệt': 'Submit for admin review',
    'Sản phẩm đã gửi': 'Submitted products', 'Chỉnh sửa / gửi lại duyệt': 'Edit / resubmit for review',
    'Lưu và gửi duyệt lại': 'Save and resubmit', 'Thay ZIP (để trống nếu giữ phiên bản hiện tại)': 'Replace ZIP (leave empty to keep current version)',
    'Dashboard': 'Dashboard', 'Số liệu tổng hợp trực tiếp từ dữ liệu PostgreSQL trong bộ lọc.': 'Summary metrics from PostgreSQL data for the selected filters.',
    'Từ ngày': 'From', 'Đến ngày': 'To', 'Nguồn dữ liệu': 'Data source', 'Kênh': 'Channel', 'Áp dụng': 'Apply', '30 ngày': '30 days',
    'Doanh thu đã trả': 'Paid revenue', 'Phần tác giả': 'Creator share', 'Phần sàn': 'Platform share',
    'Lịch sử số dư': 'Balance history', 'Thu nhập tích lũy': 'Total earnings', 'Khả dụng': 'Available', 'Khóa ví': 'Lock wallet',
    'Mở ví': 'Open wallet', 'Số tiền': 'Amount', 'Số tiền (VND)': 'Amount (VND)', 'Ngân hàng': 'Bank',
    'Số tài khoản': 'Account number', 'Số tài khoản nhận': 'Receiving account number', 'Tên chủ tài khoản': 'Account holder name',
    'Chủ tài khoản': 'Account holder', 'Nội dung chuyển khoản chính xác': 'Exact transfer description', 'Ghi chú đối soát': 'Reconciliation note',
    'Gửi yêu cầu rút': 'Request a withdrawal', 'Tạo yêu cầu rút': 'Create withdrawal request', 'Từ chối và hoàn số dư': 'Reject and return funds',
    'Đã chuyển khoản': 'Transferred', 'Đang chờ rút': 'Withdrawal pending', 'Thu hồi': 'Revoke', 'Kích hoạt': 'Activate', 'Hủy kích hoạt': 'Deactivate',
    'Xác thực': 'Verify', 'Xác thực để mở ví': 'Verify to open wallet', 'Mật khẩu': 'Password', 'Mật khẩu mới': 'New password',
    'Nhập lại mật khẩu': 'Confirm password', 'Xác nhận mật khẩu': 'Confirm password', 'Lưu mật khẩu mới': 'Save new password',
    'Gửi liên kết đặt lại': 'Send reset link', 'Đặt lại mật khẩu': 'Reset password', 'Xác thực email': 'Verify email',
    'Mã OTP': 'One-time code', 'Gửi OTP mới': 'Send a new code', 'Xác thực tài khoản': 'Verify account',
    'Nhập email để kiểm tra mã OTP. Nếu mã đã hết hạn, hệ thống sẽ gửi mã mới.': 'Enter your email to check the code. If it has expired, a new code will be sent.',
    'Mã OTP hiện tại vẫn còn hiệu lực.': 'Your current code is still valid.', 'Mã OTP đã hết hạn.': 'The code has expired.',
    'Không tìm thấy sản phẩm.': 'Product not found.', 'Không tìm thấy tài khoản.': 'Account not found.',
    'Chưa có tài khoản?': 'New to UTECommerce?', 'Đã có tài khoản?': 'Already have an account?', 'Đăng ký ngay': 'Sign up now',
    'Kết quả giao dịch': 'Transaction result', 'Đã nhận thanh toán': 'Payment received', 'Đang chờ thanh toán': 'Awaiting payment',
    'Chuyển khoản để thanh toán': 'Transfer to pay', 'Chuyển khoản ngân hàng': 'Bank transfer', 'Số tiền': 'Amount',
    'Quét QR và hệ thống tự kiểm tra giao dịch.': 'Scan the QR code; the system will verify your payment automatically.',
    'Chuyển đúng số tiền và nội dung để SePay tự ghép giao dịch. Hết hạn thì đơn bị hủy và không cấp quyền tải.': 'Transfer the exact amount with the exact description so SePay can match it. Expired orders are canceled and downloads are disabled.',
    'Xác nhận đơn hàng': 'Confirm order', 'Thông tin thanh toán': 'Payment information', 'Kết quả thanh toán': 'Payment result',
    'Đã có tài khoản?': 'Already have an account?', 'Chào mừng trở lại': 'Welcome back', 'Tạo tài khoản': 'Create account',
    'Tài nguyên số': 'Digital resources', 'Sở hữu rõ ràng': 'Clear ownership', 'Bắt đầu sáng tạo': 'Start creating',
    'Dành cho nhà sáng tạo': 'For creators', 'Tìm kiếm và xem chi tiết sản phẩm.': 'Search and view product details.',
    'Chọn tài nguyên phù hợp, thanh toán bằng QR và nhận quyền tải sau khi giao dịch được xác nhận.': 'Choose a resource, pay by QR, and get download access after payment is confirmed.',
    'Bạn đã đăng xuất.': 'You have logged out.', 'Không đăng nhập được. Kiểm tra email, mật khẩu và xác thực email.': 'Login failed. Check your email, password, and email verification.',
    'Quy trình mua hàng': 'Purchase process', 'Tất cả danh mục': 'All categories', 'Tên': 'Name', 'Tên A–Z': 'Name: A–Z',
    'Thời hạn thanh toán': 'Payment deadline', 'Họ tên': 'Full name', 'Email': 'Email', 'Thanh toán thành công': 'Payment successful',
    'Thanh toán được xác nhận tự động': 'Payment is confirmed automatically', 'Đơn hàng đã hết hạn.': 'This order has expired.',
    'Chuyển ngôn ngữ': 'Switch language', 'Bạn chưa có đơn mua.': 'You have no orders yet.',
    'Chi tiết đơn · UTECommerce': 'Order details · UTECommerce', 'Danh mục · UTECommerce': 'Categories · UTECommerce',
    'Duyệt vai trò · UTECommerce': 'Role review · UTECommerce', 'Đăng nhập · UTECommerce': 'Log in · UTECommerce',
    'Đặt lại mật khẩu · UTECommerce': 'Reset password · UTECommerce', 'Đơn mua · UTECommerce': 'Orders · UTECommerce',
    'Giỏ hàng · UTECommerce': 'Cart · UTECommerce', 'Hồ sơ · UTECommerce': 'Profile · UTECommerce',
    'Kênh tác giả · UTECommerce': 'Creator studio · UTECommerce', 'Kết quả thanh toán · UTECommerce': 'Payment result · UTECommerce',
    'Kiểm duyệt · UTECommerce': 'Moderation · UTECommerce', 'Link tải miễn phí · UTECommerce': 'Free download · UTECommerce',
    'Mở ví tác giả · UTECommerce': 'Creator wallet · UTECommerce', 'Quên mật khẩu · UTECommerce': 'Forgot password · UTECommerce',
    'Sản phẩm · UTECommerce': 'Products · UTECommerce', 'Tài khoản · UTECommerce': 'Account · UTECommerce',
    'Tạo tài khoản · UTECommerce': 'Create account · UTECommerce', 'Thông báo · UTECommerce': 'Notifications · UTECommerce',
    'Vai trò · UTECommerce': 'Roles · UTECommerce', 'Ví tác giả · UTECommerce': 'Creator wallet · UTECommerce',
    'Yêu cầu rút tiền · UTECommerce': 'Withdrawal requests · UTECommerce', 'Xác nhận đơn hàng · UTECommerce': 'Order confirmation · UTECommerce',
    'Xác thực email · UTECommerce': 'Email verification · UTECommerce', 'BẮT ĐẦU TỪ ĐIỀU BẠN CẦN': 'START WITH WHAT YOU NEED',
    'HỘP THƯ': 'INBOX', 'KHÔI PHỤC TÀI KHOẢN': 'ACCOUNT RECOVERY', 'NỀN TẢNG DÀNH CHO NHÀ SÁNG TẠO SỐ': 'A PLATFORM FOR DIGITAL CREATORS',
    'QUYỀN SỬ DỤNG': 'LICENSES', 'RÕ RÀNG TỪ ĐẦU ĐẾN CUỐI': 'CLEAR FROM START TO FINISH',
    'THANH TOÁN CHUYỂN KHOẢN': 'BANK TRANSFER PAYMENT', 'ĐÃ CẤP SAU THANH TOÁN': 'ISSUED AFTER PAYMENT',
    'Đáng Tự Hào.': 'With confidence.', 'Đăng nhập để tiếp tục khám phá UTECommerce.': 'Log in to keep exploring UTECommerce.',
    'Đăng ký tài khoản, gửi sản phẩm để xét duyệt và quản lý thu nhập từ một nơi.': 'Create an account, submit products for review, and manage your earnings in one place.',
    'Đơn hàng đã được cập nhật và license được cấp tự động.': 'The order is updated and the license has been issued automatically.',
    'Đơn hàng đã được VNPay xác nhận tự động ở phía máy chủ. License đã được cấp.': 'VNPay confirmed the payment on the server. Your license has been issued.',
    'Đơn hàng không còn chờ thanh toán.': 'This order is no longer awaiting payment.',
    'Đơn trả phí trong 30 ngày sau khi nhận lead.': 'Paid orders within 30 days after a lead is captured.',
    'Đưa sản phẩm số của bạn đến người đang tìm đúng công cụ để bắt đầu.': 'Put your digital product in front of people looking for the right tool to get started.',
    'Được xây dựng cho nhà sáng tạo': 'Built for creators', 'Được xây dựng cho nhà sáng tạo': 'Made for creators',
    'Email này đã được xác thực. Bạn có thể đăng nhập.': 'This email is verified. You can log in.',
    'Gửi admin duyệt': 'Submit for admin review', 'Hiện chưa có cổng thanh toán khả dụng. Vui lòng thử lại sau.': 'No payment method is available right now. Please try again later.',
    'Hiệu quả': 'Performance', 'Hoa hồng': 'Commission', 'hoa hồng': 'commission',
    'Hoa hồng ghi nhận khi đơn được thanh toán; link tự giới thiệu không được tính.': 'Commission is recorded after an order is paid; self-referrals do not count.',
    'Ít tìm kiếm hơn. Nhiều thời gian sáng tạo hơn.': 'Less searching. More time to create.',
    'Kết quả thanh toán': 'Payment result', 'Khám phá theo danh mục': 'Explore by category',
    'Không có yêu cầu đang chờ.': 'No pending requests.', 'Không thể xác thực phản hồi thanh toán.': 'Could not verify the payment response.',
    'Không tìm thấy tài khoản chưa xác thực bằng email này. Hãy kiểm tra lại email hoặc đăng ký tài khoản.': 'No unverified account was found for this email. Check the address or register.',
    'Lệnh rút gần đây': 'Recent withdrawals', 'License của bạn': 'Your license', 'License theo đơn hàng': 'Licenses by order', 'Lịch sử yêu cầu': 'Request history',
    'Liên kết không hợp lệ hoặc đã hết hạn. Hãy yêu cầu liên kết mới.': 'This link is invalid or expired. Request a new link.',
    'Mã OTP mới đã được gửi đến email của bạn.': 'A new one-time code was sent to your email.', 'Mã trạng thái:': 'Status code:',
    'Mô phỏng thanh toán thành công': 'Simulate successful payment', 'Mỗi license tối đa hai thiết bị. Mã thiết bị được băm trước khi lưu.': 'Each license allows up to two devices. Device IDs are hashed before storage.',
    'Mở chi tiết': 'View details', 'Mở đơn hàng để truy cập sản phẩm đã mua.': 'Open the order to access your purchased product.',
    'NỀN TẢNG DÀNH CHO NHÀ SÁNG TẠO SỐ': 'A PLATFORM FOR DIGITAL CREATORS',
    'Nếu bạn đã chuyển tiền, quản trị viên sẽ kiểm tra giao dịch đến muộn.': 'If you already transferred the money, an administrator will review the late payment.',
    'Nhận License & Tải file ZIP': 'Get your license and download the ZIP', 'Nhận license, tải file': 'Get a license and download files',
    'Nhập email đã xác thực. Chúng tôi sẽ gửi liên kết tạo mật khẩu mới nếu tìm thấy tài khoản phù hợp.': 'Enter your verified email. If an account matches, we will send a password reset link.',
    'Nhập mật khẩu tài khoản để xem số dư và giao dịch. Phiên ví sẽ tự khóa sau 5 phút.': 'Enter your account password to view your balance and transactions. The wallet locks after five minutes.',
    'Nhập thông tin tài khoản nhận tiền. Số tài khoản được mã hóa trước khi lưu.': 'Enter the receiving account details. The account number is encrypted before saving.',
    'Nút bên dưới đánh dấu đơn đã thanh toán. Không kết nối VNPay và không trừ tiền.': 'The button below marks the order as paid. It does not connect to VNPay or charge money.',
    'Quét QR SePay; hệ thống tự đối chiếu giao dịch, cập nhật đơn và cộng thu nhập tác giả.': 'Scan the SePay QR. The system matches the payment, updates the order, and credits creator earnings.',
    'Sản phẩm của bạn xứng đáng được tìm thấy.': 'Your product deserves to be discovered.',
    'Sản phẩm trả phí cấp license. Sản phẩm miễn phí gửi token tải có thời hạn qua email.': 'Paid products include a license. Free products send a time-limited download link by email.',
    'SePay đã xác nhận giao dịch.': 'SePay confirmed the payment.', 'Số dư là khoản thu nhập ghi nhận từ các đơn đã thanh toán. Yêu cầu rút sẽ được giữ khỏi số dư khả dụng trong lúc xử lý.': 'Your balance includes earnings from paid orders. Withdrawal requests are held from your available balance while processed.',
    'Sở hữu tài nguyên': 'Own your resources', 'Tài nguyên hữu ích': 'Useful resources', 'Tài nguyên số được tuyển chọn': 'Curated digital resources',
    'Tài nguyên số và trải nghiệm sở hữu được kết nối trong một marketplace.': 'Digital resources and ownership come together in one marketplace.',
    'Tài nguyên tốt.': 'Great resources.', 'Tải ZIP riêng tư, tối đa 50 MB. Sản phẩm sẽ chờ admin duyệt.': 'Upload a private ZIP, up to 50 MB. Products await administrator review.',
    'Thanh toán được đối chiếu với đơn hàng; license và quyền tải gắn với tài khoản.': 'Payments are matched to orders; licenses and download access belong to your account.',
    'Thanh toán SePay được xác nhận tự động. License và file tải được quản lý theo tài khoản.': 'SePay payments are confirmed automatically. Licenses and downloads are managed in your account.',
    'Thử tra lại': 'Try again', 'Tiếp tục thanh toán →': 'Continue to payment →', 'Tìm cảm hứng': 'Find inspiration',
    'Từ khám phá đến bắt đầu sáng tạo': 'From discovery to creation', 'URL ảnh preview công khai (1–5 URL, mỗi URL một dòng)': 'Public preview image URLs (1–5, one per line)',
    'UTECommerce · Sàn tài nguyên số': 'UTECommerce · Digital marketplace', 'UTECommerce · Tài nguyên số': 'UTECommerce · Digital resources',
    'UTECommerce là nơi khám phá và sở hữu source code, UI kit cùng template được tuyển chọn — để bạn tập trung xây dựng điều tiếp theo.': 'UTECommerce is where you discover and own curated source code, UI kits, and templates, so you can focus on what to build next.',
    'Ví thu nhập': 'Earnings wallet', 'VNPay báo giao dịch chưa thành công. Bạn có thể kiểm tra lại đơn hàng hoặc thử lại.': 'VNPay reported that payment did not succeed. Check your order or try again.',
    'Xác minh người nhận qua Casso bằng ngân hàng và số tài khoản đã nhập.': 'Verify the recipient through Casso using the bank and account number entered.',
    'Xác nhận thanh toán': 'Confirm payment', 'Xóa khỏi sàn': 'Remove from marketplace', 'Ý tưởng đi xa.': 'Take your ideas further.',
    'Xem demo sản phẩm': 'View product demo', 'Tạo & Sở hữu Sản phẩm Số': 'Create and own digital products',
    'Video giới thiệu': 'Product introduction video',
    'Video giới thiệu (MP4, WebM hoặc OGV; tối đa 50 MB)': 'Introduction video (MP4, WebM, or OGV; up to 50 MB)',
    'Video giới thiệu mới (để trống nếu giữ video hiện tại)': 'Replace introduction video (leave empty to keep the current video)',
    'Trình duyệt không hỗ trợ phát video.': 'Your browser does not support video playback.',
    'Trình duyệt không hỗ trợ phát video này.': 'Your browser does not support this video.',
    'Video giới thiệu vượt giới hạn 50 MB.': 'The introduction video exceeds the 50 MB limit.',
    'Video chỉ nhận định dạng MP4, WebM hoặc OGV.': 'Videos must use MP4, WebM, or OGV format.',
    'Định dạng file không khớp với video đã chọn.': 'The file type does not match the selected video format.',
    'File không có cấu trúc video hợp lệ.': 'The file does not contain a valid video.',
    'Không lưu được video giới thiệu.': 'Could not save the introduction video.',
    'AFFILIATE · Tạo link giới thiệu': 'AFFILIATE · Create referral links', 'AUTHOR · Đăng bán sản phẩm': 'AUTHOR · Sell products',
    'Chưa có giao dịch thu nhập.': 'No earnings transactions yet.', 'Chưa có lệnh rút.': 'No withdrawal requests yet.',
    'Chưa gửi sản phẩm.': 'No products submitted yet.', 'Chưa gửi yêu cầu.': 'No requests submitted yet.',
    'Chưa phát hành license.': 'No licenses issued yet.', 'Chưa tạo link affiliate.': 'No affiliate links created yet.',
    'Đang chờ thông báo xác nhận bảo mật từ VNPay. Trang sẽ tự làm mới trong vài giây.': 'Waiting for secure confirmation from VNPay. This page will refresh in a few seconds.',
    'D1 · Doanh thu và chia tiền': 'D1 · Revenue and payouts', 'D2 · Tải và kích hoạt': 'D2 · Downloads and activations',
    'D3 · Lead → trả phí': 'D3 · Leads to paid orders', 'D4 · Phễu hành vi': 'D4 · Behavior funnel',
    'D5 · Nguồn traffic': 'D5 · Traffic sources', 'D6 · Giám sát an toàn': 'D6 · Safety monitoring',
    'Mở chi tiết →': 'View details →', 'Gửi admin duyệt →': 'Submit for review →', 'Tải gói miễn phí →': 'Get the free download →',
    'Mô phỏng thanh toán thành công →': 'Simulate successful payment →', '← Quay lại giỏ hàng': '← Back to cart',
    'Chọn tài nguyên': 'Choose a resource', 'Nhận license, tải file': 'Get your license and download files',
    'Sản phẩm của bạn xứng đáng được tìm thấy.': 'Your product deserves to be discovered.',
    'Từ khám phá đến bắt đầu sáng tạo': 'From discovery to creation', 'Tìm cảm hứng': 'Find inspiration',
    'Xác minh người nhận qua Casso bằng ngân hàng và số tài khoản đã nhập.': 'Verify the recipient through Casso using the bank and account number entered.',
    'PENDING': 'Pending', 'SYNTHETIC': 'Sample data', 'LIVE': 'Live'
  });

  Object.assign(dictionary, {
    'Chọn sản phẩm phù hợp, thanh toán bằng QR và nhận quyền tải sau khi giao dịch được xác nhận.': 'Choose a product, pay by QR, and get download access after payment is confirmed.',
    'Chợ tài nguyên số chất lượng cao cho lập trình viên và nhà sáng tạo. Source code, UI kits và template tuyển chọn. Mua một lần, nhận license vĩnh viễn, tải an toàn.': 'A curated digital marketplace for developers and creators. Find source code, UI kits, and templates, pay once, get a lifetime license, and download securely.',
    'Chuyển khoản SePay · UTECommerce': 'SePay bank transfer · UTECommerce',
    'Chuyển tiền qua ngân hàng trước, sau đó xác nhận đã chi. Chỉ đánh dấu hoàn tất khi đã có kết quả giao dịch thành công.': 'Transfer the money first, then confirm the payout. Mark it complete only after the transaction succeeds.',
    'Chữ ký mô phỏng, chưa phải Ed25519.': 'Simulated signature; not an Ed25519 signature.',
    'Chưa xác thực email ?': 'Email not verified?', 'Đến trang đăng nhập': 'Go to login', 'Giao dịch mô phỏng': 'Simulated transaction',
    'Khám phá source code, UI kit và template phục vụ những dự án thật.': 'Explore source code, UI kits, and templates built for real projects.',
    'MỘT NƠI, NHIỀU KHẢ NĂNG': 'ONE PLACE, MANY POSSIBILITIES', 'Quản lý sản phẩm · UTECommerce': 'Manage products · UTECommerce',
    'Thanh toán demo · UTECommerce': 'Demo payment · UTECommerce', 'Tìm': 'Search', 'Yêu cầu vai trò': 'Role request',
    'Khách hàng': 'Customer', 'Người bán': 'Vendor', 'Tiếp thị liên kết': 'Affiliate',
    'Quản trị viên': 'Administrator', 'Quản lý': 'Manager', 'Người giao hàng': 'Shipper',
    'Đang hoạt động': 'Active', 'Đã khóa': 'Locked', 'Chọn vai trò': 'Select a role',
    'Gỡ vai trò Người bán': 'Remove Vendor role', 'Gỡ vai trò Tiếp thị liên kết': 'Remove Affiliate role',
    'Gỡ vai trò Quản lý': 'Remove Manager role', 'Gỡ vai trò Người giao hàng': 'Remove Shipper role',
    'Đã thu hồi vai trò: Người bán.': 'Vendor role removed.',
    'Đã thu hồi vai trò: Tiếp thị liên kết.': 'Affiliate role removed.',
    'Đã thu hồi vai trò: Quản lý.': 'Manager role removed.',
    'Đã thu hồi vai trò: Người giao hàng.': 'Shipper role removed.',
    'Đã cấp vai trò Người bán.': 'Vendor role granted.',
    'Đã cấp vai trò Tiếp thị liên kết.': 'Affiliate role granted.',
    'Đã cấp vai trò Quản lý.': 'Manager role granted.',
    'Đã cấp vai trò Người giao hàng.': 'Shipper role granted.',
    'Yêu thích · UTECommerce': 'Wishlist · UTECommerce', 'Nhận License & Tải file ZIP': 'Get a license and download the ZIP',
    'Tạo & Sở hữu Sản phẩm Số': 'Create and own digital products', '← Quay lại giỏ hàng': '← Back to cart',
    'Đến ngày': 'To date', 'PAYOUT OPERATIONS': 'PAYOUT OPERATIONS', 'Bắt đầu sáng tạo': 'Start creating'
  });
  Object.assign(dictionary, {
    'Điều hướng chính': 'Main navigation', 'Chọn ngân hàng': 'Select a bank', 'Chọn sản phẩm': 'Select a product',
    'Lọc nhanh theo danh mục': 'Quick category filters', 'Mở thông tin tài khoản': 'Open account menu',
    'Quy trình mua sản phẩm': 'Purchase process', 'Sắp xếp sản phẩm': 'Sort products', 'Thêm vào yêu thích': 'Add to wishlist',
    'Tìm sản phẩm': 'Search products', 'Tìm source code, UI kit, template...': 'Search source code, UI kits, templates...',
    'Tìm email hoặc họ tên': 'Search email or full name', 'Tìm tên hoặc mã ngân hàng': 'Search bank name or code',
    'Mã giao dịch ngân hàng hoặc lý do từ chối': 'Bank transaction ID or rejection reason', 'Mã thiết bị': 'Device ID',
    'Tên danh mục': 'Category name', 'slug-danh-muc': 'category-slug', 'vd. facebook': 'e.g. facebook',
    '123456': '123456', 'Tài khoản': 'Account', 'Chuyển ngôn ngữ': 'Switch language'
  });

  Object.assign(dictionary, {
    'Kết thúc': 'End', 'Người mua': 'Buyer', 'Biểu đồ tài chính': 'Financial dashboard',
    'Doanh số gộp': 'Gross sales', 'Doanh thu sàn sau chia': 'Platform revenue after payouts',
    'Kích hoạt License': 'License activations', 'Mức giảm (%)': 'Discount (%)',
    'Quản lý sàn': 'Marketplace management', 'Thông tin sản phẩm': 'Product information',
    'Tác giả': 'Creator', 'Tên chương trình': 'Campaign name', 'Tệp và giá bán': 'Files and pricing',
    'Ví tiếp thị': 'Affiliate wallet', 'Đơn hàng sản phẩm số': 'Digital product orders',
    'Đơn được giao': 'Assigned orders', '30 ngày gần nhất': 'Last 30 days', 'Bán chạy': 'Best sellers',
    'Bạn chưa gửi sản phẩm nào. Chọn “Thêm sản phẩm” để bắt đầu.': 'You have not submitted any products yet. Choose “Add product” to get started.',
    'Bạn chưa xem sản phẩm nào.': 'You have not viewed any products yet.',
    'Bạn không thể mua sản phẩm do chính mình đăng bán.': 'You cannot buy a product that you are selling.',
    'Chưa chọn video': 'No video selected', 'Chưa có đơn hàng cho sản phẩm của bạn.': 'There are no orders for your products yet.',
    'Chưa có đơn được phân công.': 'There are no assigned orders yet.',
    'Chưa trừ phí thanh toán và vận hành': 'Payment and operating costs not deducted',
    'Chương trình giảm giá sản phẩm': 'Product discount campaign', 'Chỉ tài khoản đã thanh toán sản phẩm này mới được đánh giá. Mỗi tài khoản đánh giá một lần.': 'Only customers who paid for this product can review it. Each account can review once.',
    'Chỉnh sửa và gửi duyệt': 'Edit and submit for review', 'Chọn Shipper': 'Select a shipper',
    'Chọn tệp': 'Choose file', 'Cấp vai trò': 'Grant role', 'Doanh số / đơn': 'Sales per order',
    'Doanh số theo ngày': 'Daily sales', 'Doanh số và thu nhập tác giả từ các đơn đã thanh toán.': 'Your sales and creator earnings from paid orders.',
    'DỮ LIỆU THEO BỘ LỌC': 'DATA FOR SELECTED FILTERS', 'Dữ liệu': 'Data', 'Giao việc': 'Assign task',
    'Giá bán': 'Price', 'Giá bán (VND)': 'Price (VND)', 'Giá trị sản phẩm của bạn trong đơn đã thanh toán.': 'Value of your products in paid orders.',
    'Giá trị sản phẩm đã bán': 'Value of products sold', 'Giám sát an toàn': 'Safety monitoring', 'Gộp theo': 'Group by',
    'Gỡ khỏi sàn': 'Remove from marketplace', 'Gửi Admin duyệt': 'Submit for admin review',
    'Gửi đánh giá': 'Submit review', 'Hoa hồng Affiliate': 'Affiliate commission', 'Hoa hồng tác giả': 'Creator commission',
    'Khuyến mãi sản phẩm': 'Product promotion', 'Khuyến mãi đang hiệu lực sẽ tự áp dụng ở trang sản phẩm, giỏ hàng và thanh toán.': 'Active promotions apply automatically on product pages, in the cart, and at checkout.',
    'Khám phá sản phẩm bán chạy': 'Explore best-selling products', 'Không có sản phẩm ở trạng thái này.': 'No products in this status.',
    'Không có đơn cần xử lý.': 'There are no orders to process.', 'Kéo thả file ZIP vào đây': 'Drag and drop a ZIP file here',
    'KẾT QUẢ GIAO DỊCH': 'TRANSACTION RESULT', 'Link hình ảnh/video (tùy chọn)': 'Image/video link (optional)',
    'Lưu riêng tư': 'Stored privately', 'Lưu tỷ lệ': 'Save rates', 'Lưu và gửi Admin duyệt': 'Save and submit for admin review',
    'Lượt tải': 'Downloads', 'Lượt tải & kích hoạt License': 'Downloads and license activations',
    'MP4, WebM hoặc OGV, tối đa 50 MB': 'MP4, WebM, or OGV, up to 50 MB', 'Mở hình ảnh/video đính kèm': 'Open attached image/video',
    'Nguồn traffic': 'Traffic sources', 'Nhận License & Tải file ZIP': 'Get a license and download the ZIP',
    'Nhận xét (tối thiểu 50 ký tự)': 'Review (at least 50 characters)', 'Phân bố hoạt động theo thời gian.': 'Activity over time.',
    'Phân chia từ các đơn đã thanh toán, theo kỳ đã chọn.': 'Payouts from paid orders, grouped by the selected period.',
    'Phân công': 'Assignment', 'Phân công xử lý giao file số': 'Assign digital delivery processing',
    'Phần affiliate (%)': 'Affiliate share (%)', 'Phần người bán (%)': 'Creator share (%)', 'Phần sàn còn lại:': 'Platform remainder:',
    'Phần sàn là số còn lại sau khi chia cho tác giả và Affiliate; chưa trừ phí cổng thanh toán, hoàn tiền hoặc chi phí vận hành.': 'The platform share is what remains after creator and affiliate payouts. Payment fees, refunds, and operating costs are not deducted.',
    'Phần thu nhập được ghi nhận sau khi chia hoa hồng.': 'Earnings recorded after commissions are distributed.',
    'Phễu hành vi toàn sàn': 'Marketplace behavior funnel', 'Quản lý người dùng': 'Manage users',
    'Quản lý sàn tài sản số': 'Digital marketplace management', 'Theo dõi người bán, danh mục, tỷ lệ chia doanh thu và tiến độ cấp file/license.': 'Track creators, categories, revenue shares, and file/license delivery progress.',
    'Quản lý sản phẩm đang bán và theo dõi trạng thái duyệt của sản phẩm đã gửi.': 'Manage listed products and track review status for submitted products.',
    'Sau khi lưu, sản phẩm sẽ chuyển sang chờ Admin duyệt. Sản phẩm đang bán sẽ tạm ẩn đến khi được duyệt.': 'After saving, the product will await admin review. A listed product will be temporarily hidden until approved.',
    'Sản phẩm chờ duyệt': 'Products awaiting review', 'Sản phẩm mới chỉ xuất hiện trên sàn sau khi Admin duyệt.': 'New products appear in the marketplace after admin approval.',
    'Sản phẩm đã xem': 'Recently viewed products', 'Sản phẩm đóng góp nhiều nhất': 'Top contributing products',
    'Sửa sản phẩm đang bán sẽ tạm ẩn sản phẩm cho đến khi Admin duyệt phiên bản mới.': 'Editing a listed product hides it temporarily until the updated version is approved.',
    'Theo dõi các giao dịch có sản phẩm của bạn. Sau khi thanh toán, hệ thống tự cấp license và quyền tải xuống.': 'Track transactions containing your products. Licenses and download access are issued after payment.',
    'Thu nhập / doanh số gộp': 'Earnings / gross sales', 'Thu nhập cao nhất': 'Highest earnings',
    'Thu nhập chỉ ghi nhận sau khi đơn thanh toán thành công. Yêu cầu rút sẽ được giữ khỏi số dư khả dụng trong lúc Admin xử lý.': 'Earnings are recorded only after successful payment. Withdrawal requests are reserved from your available balance while the admin reviews them.',
    'Thu nhập tác giả': 'Creator earnings', 'Thu nhập tác giả theo ngày': 'Daily creator earnings', 'Trong khoảng đã chọn': 'For the selected period',
    'Trung bình mỗi đơn': 'Average per order', 'Trước': 'Previous', 'Tuần': 'Week', 'Tháng': 'Month',
    'Tìm tài khoản hoặc sản phẩm': 'Search accounts or products', 'Tùy chọn': 'Optional', 'Tạo chương trình': 'Create campaign',
    'Tạo chương trình giảm giá cho sản phẩm của bạn': 'Create a discount campaign for your products', 'Tạo khuyến mãi': 'Create promotion',
    'Tổng lượt tải': 'Total downloads', 'Tổng quan doanh thu, phân chia hoa hồng và hiệu quả tài nguyên miễn phí.': 'Overview of revenue, commission payouts, and free resource performance.',
    'Tỷ lệ chia doanh thu': 'Revenue share', 'Tỷ lệ chia tác giả': 'Creator share rate', 'Tỷ lệ chuyển đổi Free → Paid': 'Free-to-paid conversion rate',
    'Tỷ lệ tính trên email nhận tài nguyên miễn phí duy nhất trong khoảng đã chọn.': 'Rate based on unique emails that received free resources during the selected period.',
    'URL ảnh preview công khai': 'Public preview image URLs', 'Xem trên sàn': 'View in marketplace',
    'Xác nhận license đã cấp và file tải sẵn sàng cho người mua.': 'Confirm the license is issued and the download is ready for the buyer.',
    'Xác nhận sẵn sàng': 'Confirm ready', 'Xóa khỏi gian hàng': 'Remove from store', 'Xếp theo thu nhập tác giả trong kỳ.': 'Ranked by creator earnings for the selected period.',
    'hoa hồng đã ghi nhận': 'commission earned', 'hoặc bấm để chọn tệp từ máy': 'or click to choose a file from your device',
    'Áp dụng cho đơn thanh toán thành công từ thời điểm cập nhật.': 'Applies to successfully paid orders from the time of update.',
    'Áp dụng trực tiếp vào giá hiển thị và giá tạo đơn trong thời gian hiệu lực.': 'Applied to displayed prices and order totals while active.',
    'Điểm đánh giá': 'Rating', 'Đánh giá cao': 'Top rated', 'Đánh giá của người mua': 'Customer reviews', 'Đã xem': 'Recently viewed',
    'Đóng ✕': 'Close ✕', 'Đăng nhập để đánh giá': 'Log in to review', 'Đăng sản phẩm số của bạn lên sàn': 'List your digital product on the marketplace',
    'ĐƠN HÀNG': 'ORDER', 'Đơn': 'Orders', 'Đơn có sản phẩm của bạn': 'Orders containing your products',
    'Đơn đã thanh toán': 'Paid orders', 'Đơn trả phí trong 30 ngày sau khi nhận tài nguyên miễn phí.': 'Paid orders within 30 days after receiving a free resource.',
    'Đơn được phân công': 'Assigned orders', 'Dành cho nhà sáng tạo': 'FOR CREATORS', 'Được cộng đồng lựa chọn': 'COMMUNITY PICKS',
    '＋ Khuyến mãi sản phẩm': '＋ Product promotions', '＋ Thêm sản phẩm': '＋ Add product', 'Khi hết hạn, đơn sẽ bị hủy và không thể tải sản phẩm.': 'When time expires, the order is canceled and the product cannot be downloaded.',
    '© UTECommerce · Marketplace tài nguyên số': '© UTECommerce · Digital resource marketplace',
    'Bắt đầu': 'Start', '. Khi hết hạn, đơn sẽ bị hủy và không thể tải sản phẩm.': '. When time expires, the order is canceled and the product cannot be downloaded.',
    '12 tài nguyên được mua nhiều nhất, cập nhật theo đơn thanh toán thành công.': 'The 12 most purchased resources, updated from successful payments.',
    '1–5 ảnh, mỗi URL một dòng': '1–5 images, one URL per line', 'Biểu đồ tài chính · UTECommerce': 'Financial dashboard · UTECommerce',
    'CHÀO MỪNG TRỞ LẠI': 'WELCOME BACK', 'Doanh thu ròng vs hoa hồng tác giả & Affiliate': 'Net revenue vs creator and affiliate commissions',
    'DÀNH CHO NHÀ SÁNG TẠO': 'FOR CREATORS', 'Lượt tải & kích hoạt License': 'Downloads and license activations',
    'Mở ví · UTECommerce': 'Open wallet · UTECommerce', 'Nhận License & Tải file ZIP': 'Get a license and download the ZIP',
    'Phần chia theo chính sách': 'Share based on policy', 'Quản lý sàn · UTECommerce': 'Marketplace management · UTECommerce',
    'Sản phẩm bán chạy': 'Best-selling products', 'Sản phẩm của tôi · UTECommerce': 'My products · UTECommerce',
    'Sản phẩm dẫn đầu trong kỳ': 'Top product for this period', 'Sản phẩm đã xem · UTECommerce': 'Recently viewed · UTECommerce',
    'Thời gian': 'Time', 'Tài chính': 'Finance', 'Tạo & Sở hữu Sản phẩm Số': 'Create and own digital products',
    'Ví thu nhập · UTECommerce': 'Earnings wallet · UTECommerce', 'XÁC NHẬN ĐƠN HÀNG': 'ORDER CONFIRMATION',
    'XÁC THỰC TÀI KHOẢN': 'ACCOUNT VERIFICATION', 'Đơn hàng · UTECommerce': 'Orders · UTECommerce',
    'Đơn đã trả tiền được tạo license tự động. Shipper ở đồ án này xác nhận quyền tải/license đã sẵn sàng, không quản lý giao hàng vật lý.': 'Paid orders receive a license automatically. In this project, the shipper confirms download/license readiness and does not handle physical delivery.',
    'Đơn được phân công · UTECommerce': 'Assigned orders · UTECommerce', 'ĐƯỢC CỘNG ĐỒNG LỰA CHỌN': 'COMMUNITY PICKS',
    'Được yêu thích': 'Most liked'
  });

  const initialLanguage = button?.dataset.userLanguage === 'en' ? 'en' : 'vi';
  let language = localStorage.getItem(storageKey) || initialLanguage;
  if (language !== 'en') language = 'vi';

  const phraseKeys = Object.keys(dictionary).filter((key) => key.length >= 5).sort((a, b) => b.length - a.length);

  function translateText(value) {
    const clean = value.trim();
    if (dictionary[clean]) return value.replace(clean, dictionary[clean]);
    let translated = value;
    for (const key of phraseKeys) {
      if (translated.includes(key)) translated = translated.split(key).join(dictionary[key]);
    }
    return translated;
  }

  function translate(root = document.body) {
    document.documentElement.lang = language;
    if (language === 'en') document.title = translateText(document.title);
    if (button) {
      button.classList.toggle('is-en', language === 'en');
      button.setAttribute('aria-pressed', language === 'en' ? 'true' : 'false');
      button.title = language === 'en' ? 'Switch to Vietnamese' : 'Switch to English';
      button.setAttribute('aria-label', button.title);
    }
    if (language !== 'en') return;

    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        return node.parentElement?.closest('script,style,noscript,textarea')
          ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT;
      }
    });
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    for (const node of nodes) {
      const raw = node.nodeValue;
      const translated = translateText(raw);
      if (translated !== raw) node.nodeValue = translated;
    }

    const elements = root.querySelectorAll ? [...root.querySelectorAll('[placeholder],[aria-label],[title],[alt]')] : [];
    if (root.matches?.('[placeholder],[aria-label],[title],[alt]')) elements.unshift(root);
    for (const el of elements) {
      for (const attr of ['placeholder', 'aria-label', 'title', 'alt']) {
        const value = el.getAttribute(attr);
        if (value) {
          const translated = translateText(value);
          if (translated !== value) el.setAttribute(attr, translated);
        }
      }
    }
    root.querySelectorAll?.('input[type="button"],input[type="submit"],input[type="reset"]').forEach((el) => {
      const translated = translateText(el.value);
      if (translated !== el.value) el.value = translated;
    });
  }

  button?.addEventListener('click', () => {
    localStorage.setItem(storageKey, language === 'en' ? 'vi' : 'en');
    location.reload();
  });
  translate();
  new MutationObserver((records) => {
    for (const record of records) {
      if (record.type === 'characterData') translate(record.target.parentElement || document.body);
      else for (const node of record.addedNodes) if (node.nodeType === Node.ELEMENT_NODE) translate(node);
    }
  }).observe(document.body, {childList: true, subtree: true, characterData: true});
})();
