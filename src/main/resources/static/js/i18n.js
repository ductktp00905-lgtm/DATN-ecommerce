/**
 * FlareHub — Bộ chuyển đổi Đa Ngôn Ngữ tức thì (VI / EN / ZH / FR / JA)
 * Tự động dịch giao diện Khách hàng & Quản trị mà không làm hỏng dữ liệu hay form server.
 * Lưu gốc tiếng Việt bằng WeakMap để chuyển qua lại 100% nguyên vẹn.
 */
(function () {
    var LANG_KEY = 'fh_lang';
    var origTextMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origPlaceholderMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var langObserver = null;
    var langTimer = null;
    var isTranslating = false;

    var LANG_META = {
        vi: { code: 'VI', flag: '🇻🇳', name: 'Tiếng Việt' },
        en: { code: 'EN', flag: '🇬🇧', name: 'English' },
        zh: { code: 'ZH', flag: '🇨🇳', name: '中文' },
        fr: { code: 'FR', flag: '🇫🇷', name: 'Français' },
        ja: { code: 'JA', flag: '🇯🇵', name: '日本語' }
    };

    // Từ điển chuẩn cho toàn bộ Giao diện Khách hàng & Quản trị
    // Định dạng: 'Tiếng Việt gốc': [EN, ZH, FR, JA]
    var DICT = {
        // --- Topbar & Header Khách hàng ---
        'Cam kết hàng chính hãng 100% · Bảo hành 12-24 tháng': ['100% Genuine Guarantee · 12-24 Month Warranty', '100% 正品保障 · 12-24个月质保', '100% Authentique · Garantie 12-24 mois', '100%正規品保証・12〜24ヶ月保証'],
        'Giao siêu tốc 2h nội thành': ['2h Express City Delivery', '同城2小时极速达', 'Livraison express 2h en ville', '市内2時間スピード配送'],
        'VÀO TRANG QUẢN TRỊ ADMIN': ['OPEN ADMIN PORTAL', '进入管理后台', 'OUVRIR LE PORTAIL ADMIN', '管理画面へ'],
        'Bảo hành': ['Warranty', '保修服务', 'Garantie', '保証'],
        'Lắp đặt': ['Installation', '安装服务', 'Installation', '設置サービス'],
        '♻️ Thu cũ đổi mới': ['♻️ Trade-In', '♻️ 以旧换新', '♻️ Reprise', '♻️ 下取り交換'],
        '👑 Tích điểm': ['👑 Rewards', '👑 会员积分', '👑 Fidélité', '👑 ポイント'],
        'Danh mục': ['Categories', '商品分类', 'Catégories', 'カテゴリー'],
        'Tất cả sản phẩm': ['All Products', '全部商品', 'Tous les produits', 'すべての商品'],
        'Tìm kiếm': ['Search', '搜索', 'Rechercher', '検索'],
        'Giỏ hàng': ['Cart', '购物车', 'Panier', 'カート'],
        'Đơn hàng': ['Orders', '我的订单', 'Commandes', '注文履歴'],
        'Đơn của tôi': ['My Orders', '我的订单', 'Mes commandes', '注文履歴'],
        'Yêu thích': ['Wishlist', '收藏夹', 'Favoris', 'お気に入り'],
        'So sánh': ['Compare', '商品对比', 'Comparer', '比較'],
        'Tài khoản': ['Account', '我的账户', 'Compte', 'アカウント'],
        'Đăng nhập': ['Sign In', '登录', 'Connexion', 'ログイン'],
        'Đăng ký': ['Register', '注册', 'Inscription', '新規登録'],
        'Đăng xuất': ['Sign Out', '退出登录', 'Déconnexion', 'ログアウト'],
        'Trang chủ': ['Home', '首页', 'Accueil', 'ホーム'],
        'Điện Máy & Smart Home': ['Electronics & Smart Home', '家电与智能家居', 'Électroménager & Maison Connectée', '家電・スマートホーム'],
        'Trang quản trị': ['Admin Portal', '管理后台', 'Portail Admin', '管理ポータル'],
        'Xem cửa hàng': ['View Store', '查看商店', 'Voir la boutique', 'ストアを見る'],
        'Thu cũ đổi mới': ['Trade-In Program', '以旧换新', 'Reprise & Échange', '下取りプログラム'],
        'Trả góp 0%': ['0% Installment', '0息分期', 'Paiement 0%', '分割払い0%'],
        'Tra cứu bảo hành điện tử': ['E-Warranty Lookup', '电子保修查询', 'Suivi de garantie', '電子保証照会'],
        'Giao diện': ['Theme', '主题风格', 'Thème', 'テーマ'],
        'Ngôn ngữ': ['Language', '语言', 'Langue', '言語'],

        // --- Danh mục sản phẩm ---
        'Tivi & Thiết bị nghe nhìn': ['TV & Audio Visual', '电视与影音设备', 'TV & Audiovisuel', 'テレビ・AV機器'],
        'Tủ lạnh & Tủ đông': ['Refrigerators & Freezers', '冰箱与冷柜', 'Réfrigérateurs & Congélateurs', '冷蔵庫・冷凍庫'],
        'Máy giặt & Máy sấy': ['Washers & Dryers', '洗衣机与干衣机', 'Lave-linge & Sèche-linge', '洗濯機・乾燥機'],
        'Điều hòa & Làm mát': ['Air Conditioners & Cooling', '空调与制冷', 'Climatisation & Refroidissement', 'エアコン・冷房'],
        'Robot & Thiết bị thông minh': ['Robots & Smart Devices', '扫地机与智能设备', 'Robots & Objets Connectés', 'ロボット・スマート機器'],
        'Gia dụng nhà bếp': ['Kitchen Appliances', '厨房电器', 'Électroménager de Cuisine', 'キッチン家電'],
        'Lọc khí & Chăm sóc sức khỏe': ['Air Purifiers & Health', '空气净化与健康', 'Purificateurs & Santé', '空気清浄・健康家電'],
        'An ninh & Nhà thông minh': ['Security & Smart Home', '安防与智能家居', 'Sécurité & Domotique', '防犯・スマートホーム'],
        'Điện thoại & Tablet': ['Phones & Tablets', '手机与平板', 'Smartphones & Tablettes', 'スマホ・タブレット'],
        'Laptop & Máy tính': ['Laptops & Computers', '笔记本与电脑', 'Ordinateurs & PC Portables', 'ノートPC・パソコン'],
        'Âm thanh & Tai nghe': ['Audio & Headphones', '音频与耳机', 'Audio & Casques', 'オーディオ・イヤホン'],
        'Máy chiếu & Giải trí': ['Projectors & Gaming', '投影与娱乐', 'Projecteurs & Jeux', 'プロジェクター・ゲーム'],

        // --- Trang sản phẩm & Chi tiết ---
        'MUA NGAY': ['BUY NOW', '立即购买', 'ACHETER', '今すぐ購入'],
        'THÊM VÀO GIỎ': ['ADD TO CART', '加入购物车', 'AJOUTER AU PANIER', 'カートに入れる'],
        'Thêm vào giỏ hàng': ['Add to Cart', '加入购物车', 'Ajouter au panier', 'カートに追加'],
        'Thêm vào yêu thích': ['Add to Wishlist', '加入收藏', 'Ajouter aux favoris', 'お気に入りに追加'],
        'Xem đánh giá khách hàng': ['View Customer Reviews', '查看客户评价', 'Voir les avis clients', 'レビューを見る'],
        'Tính trả góp 0%': ['0% Installment Calc', '0息分期计算', 'Simulateur 0%', '分割0%計算'],
        'Số lượng:': ['Quantity:', '数量：', 'Quantité :', '数量：'],
        'Hết hàng': ['Out of Stock', '已售罄', 'Rupture de stock', '在庫切れ'],
        'Còn hàng': ['In Stock', '有货', 'En stock', '在庫あり'],
        'Thông số kỹ thuật': ['Specifications', '规格参数', 'Caractéristiques', '製品仕様'],
        'Mô tả sản phẩm': ['Product Description', '商品详情', 'Description du produit', '商品説明'],
        'Đánh giá sản phẩm': ['Product Reviews', '商品评价', 'Avis sur le produit', '商品レビュー'],
        'Sản phẩm liên quan': ['Related Products', '相关商品', 'Produits similaires', '関連商品'],
        'Sắp xếp theo': ['Sort by', '排序方式', 'Trier par', '並び替え'],
        'Mới nhất': ['Newest', '最新上架', 'Plus récents', '新着順'],
        'Giá tăng dần': ['Price: Low to High', '价格从低到高', 'Prix croissant', '価格の安い順'],
        'Giá giảm dần': ['Price: High to Low', '价格从高到低', 'Prix décroissant', '価格の高い順'],
        'Bán chạy nhất': ['Best Selling', '最热销', 'Meilleures ventes', '人気順'],
        'Lọc': ['Filter', '筛选', 'Filtrer', '絞り込む'],
        'Đặt lại': ['Reset', '重置', 'Réinitialiser', 'リセット'],

        // --- Giỏ hàng & Thanh toán & Free Ship ---
        'Giỏ hàng của bạn': ['Your Shopping Cart', '您的购物车', 'Votre panier', 'ショッピングカート'],
        'Thanh Toán & Đặt Hàng': ['Checkout & Order', '结算与下单', 'Paiement & Commande', 'お会計・ご注文'],
        'Quay lại giỏ hàng': ['Back to Cart', '返回购物车', 'Retour au panier', 'カートに戻る'],
        'Địa Chỉ Nhận Hàng': ['Shipping Address', '收货地址', 'Adresse de livraison', 'お届け先住所'],
        'Thay Đổi': ['Change', '修改', 'Modifier', '変更'],
        'Mặc định': ['Default', '默认', 'Par défaut', 'デフォルト'],
        'Nhà riêng': ['Home', '住宅', 'Domicile', '自宅'],
        'Văn phòng': ['Office', '办公室', 'Bureau', '勤務先'],
        'Sản phẩm': ['Product', '商品', 'Produit', '商品'],
        'Đơn giá': ['Unit Price', '单价', 'Prix unitaire', '単価'],
        'Số lượng': ['Quantity', '数量', 'Quantité', '数量'],
        'Thành tiền': ['Subtotal', '小计', 'Sous-total', '小計'],
        'Lời nhắn:': ['Note:', '留言：', 'Message :', '備考：'],
        'FlareHub Voucher': ['Order Discount Voucher', '订单优惠券', 'Bon de réduction', '注文割引クーポン'],
        'Mã Miễn Phí Vận Chuyển (Free Ship)': ['Free Shipping Voucher', '免运费优惠券', 'Code Livraison Gratuite', '送料無料クーポン'],
        'Áp dụng Voucher': ['Select Order Voucher', '选择优惠券', 'Choisir un bon', 'クーポンを選択'],
        'Chọn mã Free Ship': ['Select Free Ship Code', '选择免运费券', 'Choisir Livraison Gratuite', '送料無料クーポン選択'],
        'Đổi Voucher': ['Change Voucher', '更换优惠券', 'Changer de bon', 'クーポン変更'],
        'Đổi mã Free Ship': ['Change Free Ship', '更换免运费券', 'Changer livraison', '送料無料変更'],
        'Áp Dụng': ['Apply', '应用', 'Appliquer', '適用'],
        'Đồng Ý': ['Confirm', '确定', 'Confirmer', '決定'],
        'Trở Lại': ['Back', '返回', 'Retour', '戻る'],
        'Phương Thức Thanh Toán': ['Payment Method', '支付方式', 'Mode de paiement', 'お支払い方法'],
        'Thanh toán khi nhận hàng (COD)': ['Cash on Delivery (COD)', '货到付款 (COD)', 'Paiement à la livraison (COD)', '代金引換 (COD)'],
        'Chuyển khoản Online VNPay / VietQR': ['Online Transfer VNPay / VietQR', '在线转账 VNPay / VietQR', 'Virement en ligne VNPay / VietQR', 'オンライン振込 VNPay / VietQR'],
        'Tổng tiền hàng:': ['Items Subtotal:', '商品总额：', 'Sous-total articles :', '商品小計：'],
        'Phí vận chuyển:': ['Shipping Fee:', '运费：', 'Frais de livraison :', '送料：'],
        'Miễn phí vận chuyển (Mã Free Ship):': ['Shipping Discount (Free Ship):', '运费减免（免邮券）：', 'Remise livraison :', '送料割引：'],
        'Voucher giảm giá:': ['Order Voucher Discount:', '订单优惠券折扣：', 'Réduction bon d’achat :', '注文クーポン割引：'],
        'Tổng thanh toán:': ['Total Payment:', '实付总额：', 'Total à payer :', 'お支払い合計：'],
        'ĐẶT HÀNG NGAY': ['PLACE ORDER NOW', '立即下单', 'COMMANDER MAINTENANT', '今すぐ注文する'],
        'Thanh toán': ['Checkout', '去结算', 'Payer', '会計へ'],
        'Xác nhận': ['Confirm', '确认', 'Confirmer', '確認'],
        'Hủy': ['Cancel', '取消', 'Annuler', 'キャンセル'],

        // --- Trạng thái đơn hàng ---
        'Chờ xác nhận': ['Pending Confirmation', '待确认', 'En attente de confirmation', '確認待ち'],
        'Chờ xử lý': ['Processing', '待处理', 'En préparation', '処理待ち'],
        'Đang chuẩn bị': ['Preparing', '备货中', 'En préparation', '準備中'],
        'Đang giao': ['Shipping', '配送中', 'En livraison', '配送中'],
        'Đang giao hàng': ['Out for Delivery', '正在配送', 'En cours de livraison', '配達中'],
        'Hoàn thành': ['Completed', '已完成', 'Terminée', '完了'],
        'Đã nhận hàng': ['Delivered', '已签收', 'Livrée', '受取済'],
        'Đã hủy': ['Cancelled', '已取消', 'Annulée', 'キャンセル済'],

        // --- Chat Hỗ trợ ---
        'Hỗ trợ trực tuyến': ['Live Support', '在线客服', 'Support en direct', 'ライブサポート'],
        'Hỗ trợ FlareHub': ['FlareHub Support', 'FlareHub 客服', 'Support FlareHub', 'FlareHub サポート'],
        'Gợi ý SP': ['Suggest', '推荐商品', 'Suggestions', '商品提案'],
        '⚡ AI Lên đơn': ['⚡ AI Order', '⚡ AI 自动下单', '⚡ Commande IA', '⚡ AI注文'],
        'Tra cứu đơn': ['Track Order', '查询订单', 'Suivi commande', '注文照会'],
        'Mã giảm giá': ['Vouchers', '优惠券', 'Codes promo', 'クーポン'],
        'Gửi': ['Send', '发送', 'Envoyer', '送信'],

        // --- Footer ---
        'Chính Hãng 100%': ['100% Genuine', '100% 正品', '100% Authentique', '100%正規品'],
        'Giao Siêu Tốc 2H': ['2H Express Delivery', '2小时极速达', 'Livraison Express 2H', '2時間スピード配送'],
        '1 Đổi 1 Trong 30 Ngày': ['30-Day 1-for-1 Exchange', '30天包换', 'Échange 30 jours', '30日間交換保証'],
        'Trả Góp 0% Lãi Suất': ['0% Interest Installment', '0息分期付款', 'Paiement 0% d’intérêt', '無金利分割払い'],
        'Danh mục thiết bị điện máy': ['Electronics Categories', '家电产品分类', 'Catégories Électroménager', '家電カテゴリー'],
        'Chính sách bán hàng': ['Sales Policies', '销售政策', 'Politiques de vente', '販売ポリシー'],
        'Hỗ trợ thanh toán': ['Payment Methods', '支持支付方式', 'Moyens de paiement', '対応決済方法'],
        'Xem trên Google Maps': ['View on Google Maps', '在谷歌地图查看', 'Voir sur Google Maps', 'Googleマップで見る'],

        // --- Admin Sidebar & Chức năng Quản trị ---
        'Tổng quan': ['Dashboard', '总览仪表盘', 'Tableau de bord', 'ダッシュボード'],
        'Bán hàng': ['Sales', '销售管理', 'Ventes', '販売管理'],
        'Voucher': ['Vouchers', '优惠券管理', 'Coupons', 'クーポン'],
        'Flash Sale': ['Flash Sale', '限时秒杀', 'Ventes Flash', 'タイムセール'],
        'Tích điểm VIP': ['VIP Loyalty', 'VIP 积分', 'Fidélité VIP', 'VIPポイント'],
        'Kho & báo cáo': ['Inventory & Reports', '库存与报表', 'Stock & Rapports', '在庫・レポート'],
        'Tồn kho': ['Inventory', '库存管理', 'Inventaire', '在庫管理'],
        'Bán chạy': ['Best Sellers', '热销排行', 'Meilleures ventes', '売れ筋'],
        'Doanh thu': ['Revenue', '营收报表', 'Chiffre d’affaires', '売上レポート'],
        'Đánh giá': ['Reviews', '客户评价', 'Avis clients', 'レビュー管理'],
        'Hỗ trợ KH': ['Customer Support', '客户支持', 'Support Client', '顧客サポート'],
        'Lịch lắp đặt': ['Installations', '安装预约', 'Installations', '設置スケジュール'],
        'Hệ thống': ['System', '系统设置', 'Système', 'システム'],
        'Nhân sự': ['Staff & HR', '人事考勤', 'Personnel & RH', '人事・勤怠'],
        'Chấm công': ['Attendance', '员工考勤', 'Pointage', '勤怠管理'],
        'AI Agent': ['AI Agent', 'AI 智能助手', 'Agent IA', 'AIエージェント'],
        'Người dùng': ['Users', '用户管理', 'Utilisateurs', 'ユーザー管理'],
        'Cửa hàng & Map': ['Store & Map', '门店与地图', 'Boutique & Carte', '店舗・マップ'],
        'Giao diện & Lễ hội': ['Themes & Holidays', '节日主题设置', 'Thèmes & Fêtes', 'テーマ・祝日設定'],
        'Reset dữ liệu': ['Reset Data', '重置数据', 'Réinitialiser', 'データ初期化'],
        'Hoặc đăng nhập nhanh bằng': ['Or sign in quickly with', '或使用以下方式快速登录', 'Ou connexion rapide avec', 'またはクイックログイン'],
        'Đăng nhập tài khoản': ['Sign In to Account', '账户登录', 'Connexion au compte', 'アカウントにログイン'],
        'Xác nhận đăng xuất': ['Confirm Sign Out', '确认退出登录', 'Confirmer la déconnexion', 'ログアウトの確認'],
        'Bạn có chắc chắn muốn đăng xuất khỏi tài khoản FlareHub hiện tại không?': ['Are you sure you want to sign out of your current FlareHub account?', '您确定要退出当前的 FlareHub 账户吗？', 'Voulez-vous vraiment vous déconnecter de votre compte FlareHub ?', '現在の FlareHub アカウントからログアウトしますか？'],
        'Ở lại': ['Stay Signed In', '取消', 'Rester connecté', 'キャンセル'],
        'Đăng xuất ngay': ['Sign Out Now', '确认退出', 'Se déconnecter', 'ログアウト'],

        // --- Trang Chấm công ---
        'Chấm công nhân viên': ['Staff Attendance & Timekeeping', '员工考勤打卡', 'Pointage du personnel', 'スタッフ勤怠管理'],
        'Chấm công vào ca': ['Clock In', '上班打卡', 'Pointer l’entrée', '出勤打刻'],
        'Chấm công ra về': ['Clock Out', '下班打卡', 'Pointer la sortie', '退勤打刻'],
        'Hành chính (08:00 - 17:30)': ['Full Day (08:00 - 17:30)', '行政班 (08:00 - 17:30)', 'Journée complète (08:00 - 17:30)', '通常勤務 (08:00 - 17:30)'],
        'Ca sáng (08:00 - 12:00)': ['Morning Shift (08:00 - 12:00)', '早班 (08:00 - 12:00)', 'Équipe du matin (08:00 - 12:00)', '早番 (08:00 - 12:00)'],
        'Ca chiều (13:00 - 17:30)': ['Afternoon Shift (13:00 - 17:30)', '中班 (13:00 - 17:30)', 'Équipe après-midi (13:00 - 17:30)', '遅番 (13:00 - 17:30)'],
        'Ca tối (17:30 - 21:30)': ['Evening Shift (17:30 - 21:30)', '晚班 (17:30 - 21:30)', 'Équipe du soir (17:30 - 21:30)', '夜番 (17:30 - 21:30)'],
        'Đúng giờ': ['On Time', '准时', 'À l’heure', '定刻'],
        'Đi muộn': ['Late', '迟到', 'En retard', '遅刻'],
        'Về sớm': ['Early Leave', '早退', 'Départ anticipé', '早退'],
        'Tăng ca': ['Overtime', '加班', 'Heures supp.', '残業'],
        'Đang trong ca': ['On Shift', '上班中', 'En service', '勤務中'],
        'Xuất bảng công CSV': ['Export Timesheet CSV', '导出考勤表 CSV', 'Exporter pointage CSV', '勤怠CSV出力'],

        // --- Trang Voucher Admin ---
        'Mã khuyến mãi': ['Promo & Free Ship Vouchers', '优惠券与免邮券', 'Coupons & Livraison', 'クーポン管理'],
        '+ Thêm voucher mới': ['+ Add New Voucher', '+ 新增优惠券', '+ Nouveau coupon', '+ クーポン追加'],
        'Mã giảm giá đơn hàng': ['Order Discount Voucher', '订单折扣券', 'Bon de réduction', '注文割引クーポン'],
        'Mã miễn phí vận chuyển': ['Free Shipping Voucher', '免运费优惠券', 'Livraison gratuite', '送料無料クーポン'],
        'Đang hoạt động': ['Active', '进行中', 'Actif', '有効'],
        'Đã tắt': ['Disabled', '已停用', 'Désactivé', '無効'],
        'Hết hạn': ['Expired', '已过期', 'Expiré', '期限切れ'],
        'Hết lượt': ['Used Up', '已领完', 'Épuisé', '上限到達'],
        'Sửa': ['Edit', '编辑', 'Modifier', '編集'],
        'Tắt': ['Disable', '停用', 'Désactiver', '無効化'],
        'Bật': ['Enable', '启用', 'Activer', '有効化']
    };

    var PLACEHOLDER_DICT = {
        'Bạn cần tìm Tivi, Tủ lạnh, Máy giặt, Robot hút bụi...': [
            'Search TVs, Refrigerators, Washers, Smart Home...',
            '搜索电视、冰箱、洗衣机、扫地机器人...',
            'Rechercher TV, Réfrigérateur, Lave-linge, Robot...',
            'テレビ、冷蔵庫、洗濯機、スマート家電を検索...'
        ],
        'Nhập câu hỏi hoặc tên sản phẩm...': [
            'Type your question or product name...',
            '输入您的问题或商品名称...',
            'Posez une question ou cherchez un produit...',
            '質問や商品名を入力してください...'
        ],
        'Lưu ý cho Shipper (VD: Giao sau 17h, gọi trước khi đến...)': [
            'Delivery note (e.g., Deliver after 5PM, call before arrival...)',
            '配送备注（例如：17点后送达，到达前致电...）',
            'Note au livreur (ex: Livrer après 17h, appeler avant...)',
            '配達メモ（例：17時以降希望、到着前に連絡など）'
        ],
        'Nhập mã riêng hoặc mã giảm giá (VD: GIAM10, TRADEIN-...)': [
            'Enter promo code (e.g. GIAM10, SALE200K...)',
            '输入优惠码（如 GIAM10, SALE200K...）',
            'Saisir un code promo (ex: GIAM10, SALE200K...)',
            'クーポンコードを入力（例：GIAM10）'
        ],
        'Nhập mã miễn phí vận chuyển (VD: FREESHIP30K, FREESHIPMAX...)': [
            'Enter Free Ship code (e.g. FREESHIP30K, FREESHIPMAX...)',
            '输入免运费码（如 FREESHIP30K, FREESHIPMAX...）',
            'Saisir code livraison gratuite (ex: FREESHIP30K)',
            '送料無料コードを入力（例：FREESHIP30K）'
        ],
        'Ghi chú ca làm việc (không bắt buộc)...': [
            'Shift note (optional)...',
            '班次备注（可选）...',
            'Note de service (facultatif)...',
            '勤務メモ（任意）...'
        ]
    };

    var LANG_IDX = { en: 0, zh: 1, fr: 2, ja: 3 };

    function translateExactOrPattern(raw, lang) {
        if (!raw || lang === 'vi') return raw;
        var idx = LANG_IDX[lang];
        if (idx === undefined) return raw;

        var trimmed = raw.trim();
        if (!trimmed) return raw;

        var lead = raw.slice(0, raw.indexOf(trimmed));
        var trail = raw.slice(raw.indexOf(trimmed) + trimmed.length);

        if (DICT[trimmed] && DICT[trimmed][idx]) {
            return lead + DICT[trimmed][idx] + trail;
        }

        // Pattern động phổ biến
        var m;
        if ((m = trimmed.match(/^Đơn hàng #(\d+)$/))) {
            var p = ['Order #' + m[1], '订单 #' + m[1], 'Commande #' + m[1], '注文 #' + m[1]];
            return lead + p[idx] + trail;
        }
        if ((m = trimmed.match(/^Còn (\d+) máy$/))) {
            var p2 = [m[1] + ' left in stock', '仅剩 ' + m[1] + ' 台', m[1] + ' en stock', '残り ' + m[1] + ' 台'];
            return lead + p2[idx] + trail;
        }
        if ((m = trimmed.match(/^(\d+) voucher khả dụng$/))) {
            var p3 = [m[1] + ' vouchers available', m[1] + ' 张优惠券可用', m[1] + ' bons disponibles', '利用可能クーポン ' + m[1] + ' 件'];
            return lead + p3[idx] + trail;
        }
        if ((m = trimmed.match(/^(\d+) mã Free Ship khả dụng$/))) {
            var p4 = [m[1] + ' Free Ship codes', m[1] + ' 张免邮券可用', m[1] + ' codes livraison', '送料無料 ' + m[1] + ' 件利用可'];
            return lead + p4[idx] + trail;
        }
        if ((m = trimmed.match(/^Giảm (\d+)%$/))) {
            var p5 = ['Save ' + m[1] + '%', '立减 ' + m[1] + '%', '-' + m[1] + '%', m[1] + '% OFF'];
            return lead + p5[idx] + trail;
        }
        return raw;
    }

    var SKIP_PARENTS = { SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, CODE: 1, PRE: 1, TEXTAREA: 1 };

    function translateSubtree(root, lang) {
        if (!root || !origTextMap) return;
        isTranslating = true;
        try {
            var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null);
            var node;
            while ((node = walker.nextNode())) {
                var parent = node.parentElement;
                if (!parent || SKIP_PARENTS[parent.tagName]) continue;
                if (parent.closest && parent.closest('[data-fh-no-i18n="1"]')) continue;

                var val = node.nodeValue;
                if (!val || !val.trim()) continue;

                if (!origTextMap.has(node)) {
                    origTextMap.set(node, val);
                }
                var orig = origTextMap.get(node);
                if (lang === 'vi') {
                    if (node.nodeValue !== orig) node.nodeValue = orig;
                } else {
                    var translated = translateExactOrPattern(orig, lang);
                    if (node.nodeValue !== translated) node.nodeValue = translated;
                }
            }

            // Placeholder inputs & textareas
            if (root.querySelectorAll) {
                var inputs = root.querySelectorAll('input[placeholder], textarea[placeholder]');
                var idx = LANG_IDX[lang];
                for (var i = 0; i < inputs.length; i++) {
                    var inp = inputs[i];
                    if (!origPlaceholderMap.has(inp)) {
                        origPlaceholderMap.set(inp, inp.getAttribute('placeholder') || '');
                    }
                    var origPh = origPlaceholderMap.get(inp);
                    if (lang === 'vi') {
                        if (inp.placeholder !== origPh) inp.placeholder = origPh;
                    } else if (idx !== undefined && PLACEHOLDER_DICT[origPh] && PLACEHOLDER_DICT[origPh][idx]) {
                        inp.placeholder = PLACEHOLDER_DICT[origPh][idx];
                    }
                }
            }
        } catch (e) {
            // ignore DOM mutation race
        } finally {
            isTranslating = false;
        }
    }

    function syncLangPickers(lang) {
        var meta = LANG_META[lang] || LANG_META.vi;
        document.querySelectorAll('[data-fh-lang-label]').forEach(function (el) {
            el.textContent = meta.flag + ' ' + meta.code;
        });
        document.querySelectorAll('[data-fh-lang-opt]').forEach(function (btn) {
            var code = btn.getAttribute('data-fh-lang-opt');
            btn.classList.toggle('active', code === lang);
        });
    }

    function ensureObserver() {
        if (langObserver || typeof MutationObserver === 'undefined' || !document.body) return;
        langObserver = new MutationObserver(function (mutations) {
            var cur = window.fhGetLang();
            if (cur === 'vi' || isTranslating) return;
            var added = false;
            for (var i = 0; i < mutations.length; i++) {
                if (mutations[i].type === 'childList' && mutations[i].addedNodes && mutations[i].addedNodes.length > 0) {
                    added = true;
                    break;
                }
            }
            if (!added) return;
            clearTimeout(langTimer);
            langTimer = setTimeout(function () {
                translateSubtree(document.body, window.fhGetLang());
            }, 130);
        });
        langObserver.observe(document.body, { childList: true, subtree: true });
    }

    window.fhGetLang = function () {
        try {
            var v = localStorage.getItem(LANG_KEY);
            return LANG_META[v] ? v : 'vi';
        } catch (e) {
            return 'vi';
        }
    };

    window.fhSetLang = function (lang, silent) {
        var normalized = LANG_META[lang] ? lang : 'vi';
        try { localStorage.setItem(LANG_KEY, normalized); } catch (e) {}
        document.documentElement.setAttribute('lang', normalized);
        syncLangPickers(normalized);
        if (document.body) {
            translateSubtree(document.body, normalized);
            if (normalized !== 'vi') ensureObserver();
        }
        // Đóng menu ngôn ngữ sau khi chọn
        document.querySelectorAll('.fh-picker-menu.open').forEach(function (m) {
            m.classList.remove('open');
        });
        if (!silent && typeof window.fhToast === 'function') {
            var meta = LANG_META[normalized];
            var toastMsg = {
                vi: 'Đã chuyển ngôn ngữ sang Tiếng Việt',
                en: 'Language switched to English',
                zh: '已切换语言为中文',
                fr: 'Langue changée en Français',
                ja: '言語を日本語に切り替えました'
            };
            window.fhToast(toastMsg[normalized] || meta.name, 'info', {
                title: meta.flag + ' ' + meta.name,
                duration: 2400
            });
        }
    };

    window.addEventListener('storage', function (ev) {
        if (ev && ev.key === LANG_KEY) {
            window.fhSetLang(ev.newValue || 'vi', true);
        }
    });

    function bootLang() {
        var cur = window.fhGetLang();
        syncLangPickers(cur);
        if (cur !== 'vi') {
            window.fhSetLang(cur, true);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bootLang);
    } else {
        bootLang();
    }
})();
