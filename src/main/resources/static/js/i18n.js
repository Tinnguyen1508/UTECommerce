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
    'Xem demo luồng mua': 'See the purchase flow', 'Mua một lần, nhận license vĩnh viễn, tải an toàn.': 'Buy once, get a lifetime license, and download securely.',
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

  const initialLanguage = button?.dataset.userLanguage === 'en' ? 'en' : 'vi';
  let language = localStorage.getItem(storageKey) || initialLanguage;
  if (language !== 'en') language = 'vi';

  function translate() {
    document.documentElement.lang = language;
    if (button) {
      button.textContent = language === 'en' ? 'VI' : 'EN';
      button.title = language === 'en' ? 'Switch to Vietnamese' : 'Switch to English';
      button.setAttribute('aria-label', button.title);
    }
    if (language !== 'en') return;

    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        return node.parentElement?.closest('script,style,noscript,textarea,select,option')
          ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT;
      }
    });
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    for (const node of nodes) {
      const raw = node.nodeValue;
      const clean = raw.trim();
      if (dictionary[clean]) node.nodeValue = raw.replace(clean, dictionary[clean]);
    }

    document.querySelectorAll('[placeholder],[aria-label],[title]').forEach((el) => {
      for (const attr of ['placeholder', 'aria-label', 'title']) {
        const value = el.getAttribute(attr);
        if (value && dictionary[value]) el.setAttribute(attr, dictionary[value]);
      }
    });
  }

  button?.addEventListener('click', () => {
    localStorage.setItem(storageKey, language === 'en' ? 'vi' : 'en');
    location.reload();
  });
  translate();
})();
