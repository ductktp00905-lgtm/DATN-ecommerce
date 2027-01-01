/**
 * FlareHub — Bộ chuyển đổi Đa Ngôn Ngữ Toàn Diện 100% (VI / EN / ZH / FR / JA)
 * 4 tầng dịch thông minh:
 *   1) Từ điển chính xác & không phân biệt hoa/thường + chuẩn hóa khoảng trắng/xuống dòng
 *   2) Mẫu câu động có số, mã đơn, giá tiền, phần trăm, lượt còn lại
 *   3) Bộ dịch cụm từ & thuật ngữ điện máy/sản phẩm/màu sắc/mô tả dài-trước-ngắn-sau
 *   4) Tự động dịch placeholder, nút submit, title, và nội dung tải động qua AJAX/Modal
 * Lưu nguyên bản tiếng Việt bằng WeakMap -> chuyển lại VI khôi phục 100% nguyên vẹn.
 */
(function () {
    var LANG_KEY = 'fh_lang';
    var origTextMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origPlaceholderMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origTitleMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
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

    var LANG_IDX = { en: 0, zh: 1, fr: 2, ja: 3 };

    // =========================================================================
    // TẦNG 1: TỪ ĐIỂN CHÍNH XÁC CHO TOÀN BỘ GIAO DIỆN KHÁCH HÀNG & QUẢN TRỊ
    // Định dạng: 'Chuỗi tiếng Việt': [EN, ZH, FR, JA]
    // =========================================================================
    var DICT = {
        // --- Topbar, Header & Băng rôn ---
        '✨ SỰ KIỆN LỄ HỘI': ['✨ FESTIVAL EVENT', '✨ 节日盛典', '✨ ÉVÉNEMENT FESTIF', '✨ 季節イベント'],
        'Cam kết hàng chính hãng 100% · Bảo hành 12-24 tháng': ['100% Genuine Guarantee · 12-24 Month Warranty', '100% 正品保障 · 12-24个月质保', '100% Authentique · Garantie 12-24 mois', '100%正規品保証・12〜24ヶ月保証'],
        'Giao siêu tốc 2h nội thành': ['2h Express City Delivery', '同城2小时极速达', 'Livraison express 2h en ville', '市内2時間スピード配送'],
        'VÀO TRANG QUẢN TRỊ ADMIN': ['OPEN ADMIN PORTAL', '进入管理后台', 'OUVRIR LE PORTAIL ADMIN', '管理画面へ'],
        'Bảo hành': ['Warranty', '保修服务', 'Garantie', '保証'],
        'Lắp đặt': ['Installation', '安装服务', 'Installation', '設置サービス'],
        '♻️ Thu cũ đổi mới': ['♻️ Trade-In', '♻️ 以旧换新', '♻️ Reprise', '♻️ 下取り交換'],
        '👑 Tích điểm': ['👑 Rewards', '👑 会员积分', '👑 Fidélité', '👑 ポイント'],
        '(Miễn phí)': ['(Free)', '（免费）', '(Gratuit)', '（無料）'],
        '(Miễn cước)': ['(Toll-Free)', '（免通话费）', '(Numéro vert)', '（通話無料）'],
        'Danh mục': ['Categories', '商品分类', 'Catégories', 'カテゴリー'],
        'Tất cả sản phẩm': ['All Products', '全部商品', 'Tous les produits', 'すべての商品'],
        'Tất cả': ['All', '全部', 'Tout', 'すべて'],
        'Tìm kiếm': ['Search', '搜索', 'Rechercher', '検索'],
        'Tra cứu': ['Track', '查询', 'Suivre', '照会'],
        'Giỏ hàng': ['Cart', '购物车', 'Panier', 'カート'],
        'Đơn hàng': ['Orders', '订单', 'Commandes', '注文'],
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
        'Thu Cũ Đổi Mới': ['Trade-In Program', '以旧换新', 'Reprise & Échange', '下取りプログラム'],
        'Trợ giá': ['Bonus', '补贴', 'Prime', '特典'],
        'Trả góp 0%': ['0% Installment', '0息分期', 'Paiement 0%', '分割払い0%'],
        'Trả Góp 0% Lãi Suất': ['0% Interest Installment', '0息分期付款', 'Paiement 0% sans frais', '金利0%分割払い'],
        'Duyệt 5p': ['5-min OK', '5分钟批', '5 min', '5分審査'],
        'Tra cứu bảo hành điện tử': ['E-Warranty Lookup', '电子保修查询', 'Suivi de garantie', '電子保証照会'],
        'Giao diện': ['Theme', '主题风格', 'Thème', 'テーマ'],
        'Ngôn ngữ': ['Language', '语言', 'Langue', '言語'],

        // --- Bộ chọn Chủ đề Sáng / Tối & 12 Chủ đề ---
        'Sáng': ['Light', '浅色', 'Clair', 'ライト'],
        'Tối': ['Dark', '深色', 'Sombre', 'ダーク'],
        '☀️ Sáng': ['☀️ Light', '☀️ 浅色', '☀️ Clair', '☀️ ライト'],
        '🌙 Tối (Rõ nét)': ['🌙 Dark (Crisp)', '🌙 深色（高清）', '🌙 Sombre (Net)', '🌙 ダーク（高コントラスト）'],
        '🎨 Chủ đề & Sáng/Tối': ['🎨 Themes & Light/Dark', '🎨 主题与明暗模式', '🎨 Thèmes & Clair/Sombre', '🎨 テーマ・明暗切替'],
        '🎨 Chủ đề cá nhân': ['🎨 Personal Theme', '🎨 个人主题', '🎨 Thème personnel', '🎨 個人テーマ'],
        'Xem trước trực tiếp': ['Live Preview', '实时预览', 'Aperçu en direct', 'ライブプレビュー'],
        'Cài đặt toàn trang →': ['Site-wide settings →', '全站设置 →', 'Paramètres globaux →', '全体設定 →'],
        'Mặc định': ['Default', '默认', 'Par défaut', '標準'],
        '🏠 Mặc định FlareHub': ['🏠 FlareHub Default', '🏠 FlareHub 默认', '🏠 FlareHub Défaut', '🏠 標準 FlareHub'],
        'Tết 2027': ['Tet 2027', '2027春节', 'Têt 2027', '旧正月2027'],
        '🧧 Tết Đinh Mùi 2027': ['🧧 Lunar New Year 2027', '🧧 2027丁未春节', '🧧 Nouvel An Lunaire 2027', '🧧 2027年旧正月'],
        'Valentine': ['Valentine', '情人节', 'St-Valentin', 'バレンタイン'],
        '💝 Valentine 14/2': ['💝 Valentine Feb 14', '💝 情人节 2/14', '💝 Saint-Valentin 14/02', '💝 バレンタイン 2/14'],
        '8/3 · 20/10': ['Women’s Day', '妇女节', 'Journée Femmes', '女性の日'],
        '🌷 Phụ nữ 8/3 & 20/10': ['🌷 Women’s Day Mar 8', '🌷 妇女节 3/8', '🌷 Journée des Femmes', '🌷 国際女性デー'],
        '30/4 · 1/5': ['Apr 30 · May 1', '4/30 · 5/1', '30/04 · 01/05', '4/30・5/1祝日'],
        '🇻🇳 Đại lễ 30/4 – 1/5': ['🇻🇳 Holiday Apr 30 – May 1', '🇻🇳 4/30–5/1 庆典', '🇻🇳 Fête 30/04 – 01/05', '🇻🇳 4/30〜5/1 祝賀'],
        'Trung Thu': ['Mid-Autumn', '中秋节', 'Mi-Automne', '中秋節'],
        '🏮 Tết Trung Thu': ['🏮 Mid-Autumn Festival', '🏮 中秋月圆节', '🏮 Fête de la Mi-Automne', '🏮 中秋の名月'],
        '2/9': ['Nat’l Day 2/9', '国庆节 9/2', 'Fête Nat. 2/9', '建国記念日'],
        '🎆 Quốc Khánh 2/9': ['🎆 National Day Sep 2', '🎆 国庆节 9/2', '🎆 Fête Nationale 02/09', '🎆 建国記念日 9/2'],
        'Halloween': ['Halloween', '万圣节', 'Halloween', 'ハロウィン'],
        '🎃 Halloween 31/10': ['🎃 Halloween Oct 31', '🎃 万圣节 10/31', '🎃 Halloween 31/10', '🎃 ハロウィン 10/31'],
        '20/11': ['Teachers 20/11', '教师节 11/20', 'Enseignants', '教師の日'],
        '📚 Nhà giáo VN 20/11': ['📚 Teachers’ Day Nov 20', '📚 越南教师节 11/20', '📚 Fête des Enseignants', '📚 教師の日 11/20'],
        'Black Friday': ['Black Friday', '黑色星期五', 'Black Friday', 'ブラックフライデー'],
        '⚡ Black Friday Sale': ['⚡ Black Friday Mega Sale', '⚡ 黑五大促', '⚡ Méga Soldes Black Friday', '⚡ ブラックフライデー'],
        'Giáng Sinh': ['Christmas', '圣诞节', 'Noël', 'クリスマス'],
        '🎄 Giáng Sinh 24/12': ['🎄 Christmas Dec 24', '🎄 圣诞节 12/24', '🎄 Noël 24/12', '🎄 クリスマス 12/24'],
        'Van Gogh': ['Van Gogh', '梵高星空', 'Van Gogh', 'ゴッホ'],
        '🎨 Van Gogh — Đêm Đầy Sao': ['🎨 Van Gogh — Starry Night', '🎨 梵高 — 星月夜', '🎨 Van Gogh — Nuit Étoilée', '🎨 ゴッホ — 星月夜'],
        'Tùy chỉnh': ['Custom', '自定义', 'Personnalisé', 'カスタム'],
        '⚠ Đang xem trước — bấm "Lưu giao diện" để giữ lại!': ['⚠ Previewing — click "Save Theme" to keep it!', '⚠ 预览中 — 点击“保存主题”以保留！', '⚠ Aperçu — cliquez sur « Enregistrer » !', '⚠ プレビュー中 —「保存」を押して確定！'],
        '↺ Theo cửa hàng': ['↺ Store Default', '↺ 跟随店铺', '↺ Par défaut', '↺ ストア設定'],
        '💾 Lưu giao diện': ['💾 Save Theme', '💾 保存主题', '💾 Enregistrer', '💾 テーマを保存'],

        // --- Thông báo giao hàng (Header) ---
        'Thông báo giao hàng:': ['Delivery Alert:', '配送通知：', 'Avis de livraison :', '配送のお知らせ：'],
        'đã được giao hoàn thành! Vui lòng xác nhận bạn': ['has been delivered! Please confirm whether you', '已配送完成！请确认您', 'a été livrée ! Veuillez confirmer si vous avez', 'の配達が完了しました！商品を受け取ったか'],
        'đã nhận': ['received', '已收到', 'bien reçu', '受取済み'],
        'hay': ['or', '还是', 'ou', 'または'],
        'chưa nhận được hàng': ['have not received it', '未收到商品', 'non reçu le colis', '未着か'],
        'và đánh giá sản phẩm.': ['and review the product.', '并评价商品。', 'et évaluer le produit.', 'ご確認の上レビューをご投稿ください。'],
        'Bạn có': ['You have', '您有', 'Vous avez', '現在'],
        'đơn hàng đã giao hoàn thành (gần nhất': ['delivered orders (latest', '笔已送达订单（最近', 'commandes livrées (dernière', '件の配達完了注文（最新'],
        ') đang chờ xác nhận đã nhận hàng & đánh giá sản phẩm.': [') awaiting delivery confirmation & product review.', '）等待确认收货与商品评价。', ') en attente de confirmation & d’avis.', '）が受取確認とレビュー待ちです。'],
        'Xác nhận & Đánh giá ngay': ['Confirm & Review Now', '立即确认并评价', 'Confirmer & Évaluer', '今すぐ確認＆レビュー'],

        // --- 14 Danh mục sản phẩm chính xác từ DB ---
        'Tivi & Thiết bị nghe nhìn': ['TV & Audio Visual', '电视与影音设备', 'TV & Audiovisuel', 'テレビ・AV機器'],
        'Tủ lạnh & Tủ đông': ['Refrigerators & Freezers', '冰箱与冷柜', 'Réfrigérateurs & Congélateurs', '冷蔵庫・冷凍庫'],
        'Máy giặt & Máy sấy': ['Washers & Dryers', '洗衣机与干衣机', 'Lave-linge & Sèche-linge', '洗濯機・乾燥機'],
        'Điều hòa & Làm mát': ['Air Conditioners & Cooling', '空调与制冷', 'Climatisation & Refroidissement', 'エアコン・冷房'],
        'Robot & Thiết bị thông minh': ['Robots & Smart Devices', '扫地机与智能设备', 'Robots & Objets Connectés', 'ロボット・スマート機器'],
        'Gia dụng nhà bếp': ['Kitchen Appliances', '厨房电器', 'Électroménager de Cuisine', 'キッチン家電'],
        'Lọc khí & Chăm sóc sức khỏe': ['Air Purifiers & Health', '空气净化与健康', 'Purificateurs & Santé', '空気清浄・健康家電'],
        'An ninh & Nhà thông minh': ['Security & Smart Home', '安防与智能家居', 'Sécurité & Domotique', '防犯・スマートホーム'],
        'Điện thoại & Tablet': ['Phones & Tablets', '手机与平板', 'Smartphones & Tablettes', 'スマホ・タブレット'],
        'Điện thoại & Máy tính bảng': ['Phones & Tablets', '手机与平板电脑', 'Smartphones & Tablettes', 'スマホ・タブレット'],
        'Laptop & Máy tính': ['Laptops & Computers', '笔记本与电脑', 'Ordinateurs & PC Portables', 'ノートPC・パソコン'],
        'Âm thanh & Tai nghe': ['Audio & Headphones', '音频与耳机', 'Audio & Casques', 'オーディオ・イヤホン'],
        'Máy chiếu & Giải trí': ['Projectors & Gaming', '投影与娱乐', 'Projecteurs & Jeux', 'プロジェクター・ゲーム'],
        'Máy chiếu & Giải trí tại gia': ['Projectors & Home Entertainment', '投影与家庭娱乐', 'Projecteurs & Divertissement', 'プロジェクター・ホームシアター'],
        'Năng lượng & Thiết bị phòng tắm': ['Water Heaters & Bath Tech', '热水器与卫浴设备', 'Chauffe-eau & Salle de bain', '給湯・バスルーム機器'],
        'Thiết bị làm đẹp & Cá nhân': ['Beauty & Personal Care', '美容与个护电器', 'Beauté & Soins Personnels', '美容・パーソナルケア'],

        // --- Hero Slider, Banner Lễ Hội & Khối Khuyến Mãi Trang Chủ ---
        'ĐẠI TIỆC ĐIỆN MÁY 2026': ['MEGA ELECTRONICS FEST 2026', '2026家电狂欢节', 'GRANDE FÊTE ÉLECTRO 2026', '2026家電メガフェス'],
        'CÔNG NGHỆ AI DD THÔNG MINH': ['SMART AI DD TECHNOLOGY', '智能 AI DD 科技', 'TECHNOLOGIE AI DD INTELLIGENTE', 'スマートAI DD技術'],
        'TỰ GIẶT GIẺ & SẤY KHÔ': ['AUTO MOP WASH & DRY', '自动洗烘拖布', 'LAVAGE & SÉCHAGE AUTO', '自動モップ洗浄＆乾燥'],
        'TIẾT KIỆM ĐIỆN INVERTER': ['INVERTER ENERGY SAVING', '变频节能科技', 'ÉCONOMIE INVERTER', 'インバーター省エネ'],
        'Chính hãng FlareHub': ['Official FlareHub', 'FlareHub 官方正品', 'Officiel FlareHub', 'FlareHub正規取扱'],
        'Xem Sản Phẩm →': ['View Product →', '查看商品 →', 'Voir le produit →', '商品を見る →'],
        'Xem Sản Phẩm': ['View Product', '查看商品', 'Voir le produit', '商品を見る'],
        'Smart Tivi 4K': ['4K Smart TV', '4K 智能电视', 'Smart TV 4K', '4Kスマートテレビ'],
        'Sắc nét sống động': ['Vivid 4K clarity', '高清生动画质', 'Netteté 4K éclatante', '鮮やかな4K映像'],
        'Tủ Lạnh Inverter': ['Inverter Fridge', '变频冰箱', 'Réfrigérateur Inverter', 'インバーター冷蔵庫'],
        'Tiết kiệm điện 40%': ['40% energy savings', '节能省电 40%', 'Économie d’énergie 40%', '消費電力40%削減'],
        'Máy Giặt AI DD': ['AI DD Washer', 'AI DD 洗衣机', 'Lave-linge AI DD', 'AI DD洗濯機'],
        'Bảo vệ sợi vải': ['Fabric care tech', '智能呵护衣物', 'Protection des fibres', '衣類を優しくケア'],
        'Robot Dreame': ['Dreame Robot', '追觅扫地机', 'Robot Dreame', 'Dreameロボット'],
        'Tự giặt & sấy khô': ['Auto wash & dry', '自动洗烘一体', 'Lavage & séchage auto', '自動洗浄＆乾燥'],
        'CHƯƠNG TRÌNH ĐỘC QUYỀN': ['EXCLUSIVE PROGRAM', '专属活动', 'OFFRE EXCLUSIVE', '限定プログラム'],
        'Chương trình độc quyền': ['Exclusive Program', '专属活动', 'Offre exclusive', '限定プログラム'],
        'Trợ giá lên đời tivi, máy lạnh đến 2.500.000₫ →': ['Trade-in bonus up to 2,500,000₫ for TV & AC →', '电视空调以旧换新最高补贴 2,500,000₫ →', 'Bonus reprise jusqu’à 2 500 000₫ TV & Clim →', 'テレビ・エアコン下取り最大250万₫割引 →'],
        'ƯU ĐÃI TÀI CHÍNH': ['FINANCING OFFER', '金融优惠', 'OFFRE FINANCEMENT', 'お支払い特典'],
        'Ưu đãi tài chính': ['Financing Offer', '金融优惠', 'Offre financement', 'お支払い特典'],
        'Duyệt hồ sơ nhanh chỉ 5 phút →': ['Fast 5-minute approval →', '5分钟极速审批 →', 'Validation rapide en 5 min →', '最短5分でスピード審査 →'],
        'DỊCH VỤ TẬN TÂM': ['DEDICATED SERVICE', '贴心服务', 'SERVICE DÉDIÉ', '安心サポート'],
        'Dịch vụ tận tâm': ['Dedicated Service', '贴心服务', 'Service dédié', '安心サポート'],
        'Miễn Phí Giao & Lắp': ['Free Delivery & Setup', '免费配送与安装', 'Livraison & Pose Gratuites', '配送・設置無料'],
        'Kỹ thuật viên chuyên nghiệp hỗ trợ tận nhà →': ['Certified technicians support at your home →', '专业工程师上门安装服务 →', 'Techniciens qualifiés à domicile →', '専門スタッフが出張設置サポート →'],
        'Bấm chọn nhanh ngành hàng để lọc sản phẩm ngay': ['Click a category to filter products instantly', '点击品类立即筛选商品', 'Cliquez sur une catégorie pour filtrer', 'カテゴリーを選んで即座に絞り込み'],
        'ngành hàng chính hãng': ['official categories', '官方正品品类', 'catégories officielles', '公式カテゴリー'],
        '⚡ FLASH SALE GIỜ VÀNG': ['⚡ GOLDEN HOUR FLASH SALE', '⚡ 限时黄金秒杀', '⚡ VENTE FLASH HEURE D’OR', '⚡ タイムセール開催中'],
        'Giá sốc có hạn': ['Limited-Time Deals', '限量特惠', 'Offres limitées', '数量限定特価'],
        '✨ Khám phá ưu đãi lễ hội →': ['✨ Explore Holiday Deals →', '✨ 探索节日特惠 →', '✨ Découvrir les offres festives →', '✨ セール特典を見る →'],
        '▴ Thu gọn': ['▴ Collapse', '▴ 收起', '▴ Réduire', '▴ 折りたたむ'],
        '👁 Mở ảnh lễ hội': ['👁 Show Holiday Art', '👁 展开节日大图', '👁 Afficher l’affiche', '👁 バナーを開く'],

        // --- Footer đầy đủ ---
        'Chính Hãng 100%': ['100% Authentic', '100% 正品保证', '100% Authentique', '100%正規品'],
        'Bảo hành 12 - 24 tháng chính hãng': ['Official 12-24 month warranty', '官方12-24个月质保', 'Garantie officielle 12-24 mois', 'メーカー12〜24ヶ月保証'],
        'Giao Siêu Tốc 2H': ['2H Express Delivery', '2小时极速配送', 'Livraison Express 2H', '2時間スピード配送'],
        'Miễn phí lắp đặt tận nơi': ['Free on-site installation', '免费上门安装', 'Installation gratuite à domicile', '無料出張設置サービス'],
        '1 Đổi 1 Trong 30 Ngày': ['30-Day 1-for-1 Exchange', '30天只换不修', 'Échange 1 pour 1 sous 30 jours', '30日間新品交換保証'],
        'Lỗi do nhà sản xuất đổi ngay': ['Instant replacement on defects', '质量问题立即换新', 'Remplacement immédiat si défaut', '初期不良は即交換'],
        'Thủ tục tiện lợi duyệt 5 phút': ['Easy 5-minute approval', '便捷手续5分钟审批', 'Validation simple en 5 min', '簡単手続き・5分審査'],
        'Gọi mua hàng:': ['Sales Hotline:', '购机咨询：', 'Ventes :', '購入相談：'],
        'Khiếu nại, góp ý:': ['Feedback & Support:', '投诉与建议：', 'Réclamations :', 'ご意見・苦情：'],
        'Bảo hành & Kỹ thuật:': ['Warranty & Tech:', '保修与技术：', 'Garantie & SAV :', '保証・修理：'],
        'Danh mục thiết bị điện máy': ['Electronics Categories', '家电产品分类', 'Catégories Électroménager', '家電カテゴリー'],
        '♻️ Thu cũ đổi mới trợ giá đến 2tr': ['♻️ Trade-In Bonus up to 2M₫', '♻️ 以旧换新最高补200万₫', '♻️ Reprise jusqu’à 2M₫', '♻️ 下取り最大200万₫還元'],
        'Mua trả góp 0% lãi suất': ['Buy with 0% Installment', '0息分期购机', 'Achat en 0% sans frais', '金利0%分割購入'],
        'Chính sách bán hàng': ['Store Policies', '销售政策', 'Politiques du magasin', 'ストア規約・サービス'],
        'Tra cứu bảo hành điện tử & Đổi 1-1': ['E-Warranty Lookup & 1-for-1 Exchange', '电子保修查询与换新', 'Suivi garantie & Échange 1-1', '電子保証照会・交換'],
        'Đặt lịch Lắp đặt & Bảo trì tận nhà': ['Book Home Installation & Maintenance', '预约上门安装与保养', 'Réserver installation & entretien', '出張設置・点検予約'],
        'Định giá Thu cũ đổi mới trực tuyến': ['Online Trade-In Valuation', '在线以旧换新估价', 'Estimation reprise en ligne', 'オンライン下取り査定'],
        'Tích điểm F-Member VIP · Điểm danh & Vòng quay': ['F-Member VIP Points · Check-in & Lucky Wheel', 'VIP 会员积分 · 签到与转盘', 'Points VIP · Pointage & Roue', 'VIPポイント・出席＆ルーレット'],
        'Chính sách bảo hành 12 - 24 tháng': ['12-24 Month Warranty Policy', '12-24个月质保政策', 'Politique de garantie 12-24 mois', '12〜24ヶ月保証ポリシー'],
        'Chính sách 1 đổi 1 trong 30 ngày': ['30-Day 1-for-1 Exchange Policy', '30天换新政策', 'Politique d’échange 30 jours', '30日間交換ポリシー'],
        'Chính sách giao hàng siêu tốc 2h': ['2h Express Delivery Policy', '2小时极速配送政策', 'Politique livraison express 2h', '2時間配送ポリシー'],
        'Chính sách thanh toán an toàn': ['Secure Payment Policy', '安全支付政策', 'Politique paiement sécurisé', '安全決済ポリシー'],
        'Chính sách bảo mật thông tin': ['Privacy Policy', '隐私保护政策', 'Politique de confidentialité', 'プライバシーポリシー'],
        'Chương trình thu cũ đổi mới': ['Trade-In Program', '以旧换新计划', 'Programme de reprise', '下取りプログラム'],
        'Hướng dẫn mua trả góp duyệt 5 phút': ['5-Minute Installment Guide', '5分钟分期指南', 'Guide paiement en plusieurs fois', '5分分割払いガイド'],
        'Hệ thống cửa hàng': ['Store Locations', '门店信息', 'Nos Magasins', '店舗案内'],
        'Giờ mở cửa:': ['Opening Hours:', '营业时间：', 'Horaires :', '営業時間：'],
        'Xem trên Google Maps': ['View on Google Maps', '在谷歌地图查看', 'Voir sur Google Maps', 'Googleマップで見る'],
        'Hỗ trợ thanh toán': ['Payment Methods', '支持支付方式', 'Moyens de paiement', '対応決済方法'],
        '✓ Đã thông báo Bộ Công Thương': ['✓ Registered with Ministry of Industry & Trade', '✓ 已在工贸部备案', '✓ Enregistré Ministère du Commerce', '✓ 商工省届出済み'],
        '. Tất cả quyền được bảo lưu.': ['. All rights reserved.', '。保留所有权利。', '. Tous droits réservés.', '。無断転載禁止。'],
        'Giao dịch an toàn mã hóa SSL 256-bit · Bảo mật thông tin thanh toán chuẩn quốc tế': ['256-bit SSL Encrypted Checkout · International Payment Security', '256位 SSL 加密安全交易 · 国际支付安全标准', 'Transactions sécurisées SSL 256 bits · Norme internationale', '256ビットSSL暗号化決済・国際セキュリティ基準準拠'],

        // --- Sản phẩm, Chi tiết, Lọc, Sắp xếp ---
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
        'Đặt lại bộ lọc': ['Reset Filters', '重置筛选', 'Réinitialiser filtres', 'フィルター解除'],
        'Bộ lọc tìm kiếm': ['Search Filters', '搜索筛选', 'Filtres de recherche', '検索フィルター'],
        'Khoảng giá': ['Price Range', '价格区间', 'Fourchette de prix', '価格帯'],
        'Từ (₫)': ['From (₫)', '最低 (₫)', 'De (₫)', '下限 (₫)'],
        'Đến (₫)': ['To (₫)', '最高 (₫)', 'À (₫)', '上限 (₫)'],
        'Áp dụng': ['Apply', '应用', 'Appliquer', '適用'],
        'Áp Dụng': ['Apply', '应用', 'Appliquer', '適用'],
        'Xem chi tiết': ['View Details', '查看详情', 'Voir détails', '詳細を見る'],

        // --- Giỏ hàng, Thanh toán, Voucher Gộp Shopee ---
        'Giỏ hàng của bạn': ['Your Shopping Cart', '您的购物车', 'Votre panier', 'ショッピングカート'],
        'Chọn tất cả': ['Select All', '全选', 'Tout sélectionner', 'すべて選択'],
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
        'FlareHub Voucher': ['FlareHub Vouchers', 'FlareHub 优惠券', 'Bons FlareHub', 'FlareHubクーポン'],
        'Chọn FlareHub Voucher': ['Select FlareHub Vouchers', '选择 FlareHub 优惠券', 'Choisir des bons FlareHub', 'FlareHubクーポン選択'],
        'Chọn hoặc nhập mã Voucher': ['Select or Enter Voucher', '选择或输入优惠券', 'Choisir ou saisir un bon', 'クーポンを選択・入力'],
        'Đổi Voucher / Free Ship': ['Change Voucher / Free Ship', '更换优惠券 / 免邮券', 'Changer bon / livraison', 'クーポン・送料無料を変更'],
        'Mã Voucher': ['Voucher Code', '优惠券码', 'Code Promo', 'クーポンコード'],
        '🚚 Mã Miễn Phí Vận Chuyển (Free Ship) — Chọn tối đa 1 mã': ['🚚 Free Shipping Vouchers — Select up to 1', '🚚 免运费券 — 最多选择1张', '🚚 Codes Livraison Gratuite — Max 1', '🚚 送料無料クーポン — 最大1枚選択'],
        '🎟 Voucher Giảm Giá Đơn Hàng — Chọn tối đa 1 mã': ['🎟 Order Discount Vouchers — Select up to 1', '🎟 订单满减优惠券 — 最多选择1张', '🎟 Bons de Réduction — Max 1', '🎟 注文割引クーポン — 最大1枚選択'],
        'Chọn đồng thời 1 Mã Miễn Phí Vận Chuyển (Free Ship) + 1 Voucher Giảm Giá Đơn Hàng ngay trong cùng hộp thoại!': [
            'Combine 1 Free Shipping voucher + 1 Order Discount voucher in one place!',
            '可同时叠加使用 1 张免运费券 + 1 张订单优惠券！',
            'Cumulez 1 code Livraison Gratuite + 1 bon de réduction en un seul clic !',
            '送料無料クーポン1枚＋注文割引クーポン1枚を同時に適用できます！'
        ],
        'Chưa chọn Voucher nào': ['No voucher selected', '暂未选择优惠券', 'Aucun bon sélectionné', 'クーポン未選択'],
        'Bỏ chọn tất cả mã': ['Clear all selections', '取消全部选择', 'Tout désélectionner', '選択をすべて解除'],
        'Lựa chọn tốt nhất': ['Best Choice', '最优推荐', 'Meilleur choix', '最もお得'],
        'Tiết kiệm ship nhất': ['Best Shipping Deal', '最省运费', 'Meilleure livraison', '送料最大割引'],
        'Mã riêng của bạn': ['Your Exclusive Code', '您的专属码', 'Votre code privé', 'あなた専用コード'],
        'Không yêu cầu đơn tối thiểu': ['No minimum spend', '无最低消费要求', 'Sans minimum d’achat', '最低購入額なし'],
        'Đồng Ý': ['Confirm', '确定', 'Confirmer', '決定'],
        'Trở Lại': ['Back', '返回', 'Retour', '戻る'],
        'Phương Thức Thanh Toán': ['Payment Method', '支付方式', 'Mode de paiement', 'お支払い方法'],
        'Thanh toán khi nhận hàng (COD)': ['Cash on Delivery (COD)', '货到付款 (COD)', 'Paiement à la livraison (COD)', '代金引換 (COD)'],
        'Chuyển khoản Online VNPay / VietQR': ['Online Transfer VNPay / VietQR', '在线转账 VNPay / VietQR', 'Virement en ligne VNPay / VietQR', 'オンライン振込 VNPay / VietQR'],
        'Tổng tiền hàng:': ['Items Subtotal:', '商品总额：', 'Sous-total articles :', '商品小計：'],
        'Phí vận chuyển:': ['Shipping Fee:', '运费：', 'Frais de livraison :', '送料：'],
        'Miễn phí vận chuyển (Mã Free Ship):': ['Shipping Discount (Free Ship):', '运费减免（免邮券）：', 'Remise livraison :', '送料割引：'],
        'Voucher giảm giá:': ['Order Voucher Discount:', '订单优惠券折扣：', 'Réduction bon d’achat :', '注文クーポン割引：'],
        'Tổng thanh toán:': ['Grand Total:', '实付总额：', 'Total à payer :', 'お支払い合計：'],
        'ĐẶT HÀNG NGAY': ['PLACE ORDER NOW', '立即下单', 'COMMANDER MAINTENANT', '今すぐ注文する'],
        'Miễn Phí 0 ₫': ['Free 0 ₫', '免运费 0 ₫', 'Gratuit 0 ₫', '無料 0 ₫'],

        // --- Đăng nhập, OTP 2FA, Đăng xuất ---
        'Đăng nhập tài khoản': ['Sign In to Account', '账户登录', 'Connexion au compte', 'アカウントにログイン'],
        'Chào mừng bạn trở lại với cửa hàng FlareHub': ['Welcome back to FlareHub Store', '欢迎回到 FlareHub 商城', 'Bon retour chez FlareHub', 'FlareHubへおかえりなさい'],
        '🔐 Bảo mật 2 lớp: Bắt buộc xác nhận mã OTP 6 số cho mọi phương thức': ['🔐 2FA Security: 6-digit OTP required for every login method', '🔐 双重安全验证：所有登录方式均需6位OTP验证码', '🔐 Sécurité 2FA : Code OTP 6 chiffres requis partout', '🔐 2段階認証：全ログイン方法で6桁OTP必須'],
        'Tên đăng nhập': ['Username', '用户名', 'Identifiant', 'ユーザー名'],
        'Mật khẩu': ['Password', '密码', 'Mot de passe', 'パスワード'],
        '🔐 Đăng nhập & Nhận mã OTP': ['🔐 Sign In & Get OTP', '🔐 登录并获取 OTP', '🔐 Connexion & Recevoir OTP', '🔐 ログイン＆OTP取得'],
        'Hoặc đăng nhập nhanh bằng (Có xác thực OTP)': ['Or quick sign in with (OTP Required)', '或快速登录（需 OTP 验证）', 'Ou connexion rapide (OTP requis)', 'またはクイックログイン（OTP必須）'],
        'Chưa có tài khoản FlareHub?': ['New to FlareHub?', '还没有 FlareHub 账号？', 'Nouveau sur FlareHub ?', 'FlareHubアカウントをお持ちでないですか？'],
        'Đăng ký ngay': ['Register Now', '立即注册', 'S’inscrire', '今すぐ登録'],
        'Xác nhận đăng xuất': ['Confirm Sign Out', '确认退出登录', 'Confirmer la déconnexion', 'ログアウトの確認'],
        'Bạn có chắc chắn muốn đăng xuất khỏi tài khoản FlareHub hiện tại không?': [
            'Are you sure you want to sign out of your current FlareHub account?',
            '您确定要退出当前的 FlareHub 账户吗？',
            'Voulez-vous vraiment vous déconnecter de votre compte FlareHub ?',
            '現在のFlareHubアカウントからログアウトしてもよろしいですか？'
        ],
        'Ở lại': ['Stay Signed In', '留在此处', 'Rester connecté', 'キャンセル'],
        'Đăng xuất ngay': ['Sign Out Now', '立即退出', 'Se déconnecter', 'ログアウトする'],

        // --- Chat Hỗ Trợ ---
        'Hỗ trợ trực tuyến': ['Live Support', '在线客服', 'Support en direct', 'オンラインサポート'],
        'Hỗ trợ FlareHub': ['FlareHub Support', 'FlareHub 客服中心', 'Support FlareHub', 'FlareHub サポート'],
        'Gửi': ['Send', '发送', 'Envoyer', '送信'],
        'Gợi ý SP': ['Suggest', '推荐商品', 'Suggestions', 'おすすめ'],
        'Tra cứu đơn': ['Track Order', '查询订单', 'Suivi commande', '注文照会'],
        'Mã giảm giá': ['Vouchers', '优惠券', 'Promos', 'クーポン'],
        'Thanh toán': ['Checkout', '去结算', 'Paiement', 'お会計'],

        // --- Trang Quản Trị & Chấm Công ---
        'Tổng quan': ['Dashboard', '概览仪表盘', 'Tableau de bord', 'ダッシュボード'],
        'Bán hàng': ['Sales', '销售管理', 'Ventes', '販売管理'],
        'Kho & báo cáo': ['Inventory & Reports', '库存与报表', 'Stock & Rapports', '在庫・レポート'],
        'Hệ thống': ['System', '系统设置', 'Système', 'システム'],
        'Tồn kho': ['Inventory', '库存管理', 'Inventaire', '在庫管理'],
        'Bán chạy': ['Best Sellers', '热销榜', 'Meilleures ventes', '売れ筋'],
        'Doanh thu': ['Revenue', '营收报表', 'Chiffre d’affaires', '売上レポート'],
        'Đánh giá': ['Reviews', '客户评价', 'Avis clients', 'レビュー'],
        'Hỗ trợ KH': ['Support', '客户支持', 'Support client', '顧客サポート'],
        'Lịch lắp đặt': ['Installations', '安装预约', 'Installations', '設置予約'],
        'Tích điểm VIP': ['VIP Loyalty', 'VIP 积分', 'Fidélité VIP', 'VIPポイント'],
        'Giao diện & Chủ đề': ['Themes & Studio', '主题与节日风格', 'Thèmes & Studio', 'テーマ設定'],
        'Chấm công': ['Attendance', '员工考勤', 'Pointage', '勤怠管理'],
        'Chấm công nhân viên': ['Staff Attendance', '员工考勤管理', 'Pointage du personnel', 'スタッフ勤怠管理'],
        '⏰ Chấm công nhân viên': ['⏰ Staff Attendance', '⏰ 员工考勤管理', '⏰ Pointage du personnel', '⏰ スタッフ勤怠管理'],
        'Chấm công vào ca': ['Clock In', '上班打卡', 'Pointer l’arrivée', '出勤打刻'],
        'Chấm công ra về': ['Clock Out', '下班打卡', 'Pointer le départ', '退勤打刻'],
        '👑 Chế độ Quản lý & Giám sát Chấm công': ['👑 Owner Attendance Monitoring Mode', '👑 店主考勤监控管理模式', '👑 Mode Supervision Pointage (Admin)', '👑 管理者 勤怠監視モード'],
        'Chủ cửa hàng (ADMIN)': ['Store Owner (ADMIN)', '店主（管理员）', 'Propriétaire (ADMIN)', 'オーナー（管理者）'],
        'Tổng ngày công đội ngũ': ['Team Work Days', '团队出勤总天数', 'Jours travaillés équipe', 'チーム出勤日数'],
        'Tổng giờ làm việc đội ngũ': ['Team Total Hours', '团队总工时', 'Total heures équipe', 'チーム総労働時間'],
        'Lượt đúng giờ / Tăng ca': ['On-Time / Overtime', '准时 / 加班次数', 'À l’heure / Heures sup.', '定時・残業回数'],
        'Lượt đi muộn / Về sớm': ['Late / Early Leave', '迟到 / 早退次数', 'Retards / Départs tôt', '遅刻・早退回数'],
        '👥 Bảng chấm công toàn đội ngũ (Quản trị viên)': ['👥 Team Attendance Sheet (Admin)', '👥 全员考勤汇总表（管理员）', '👥 Feuille de pointage équipe (Admin)', '👥 全スタッフ勤怠一覧（管理者）'],
        'Trạng thái ca làm việc hôm nay': ['Today’s Shift Status', '今日班次状态', 'Statut du service', '本日の勤務状況'],
        'Số ngày công tháng này': ['Work Days This Month', '本月出勤天数', 'Jours travaillés ce mois', '今月の出勤日数'],
        'Tổng giờ làm việc': ['Total Work Hours', '总工作时长', 'Heures travaillées', '総労働時間'],
        'Ngày đi đúng giờ / Tăng ca': ['On-Time / Overtime Days', '准时 / 加班天数', 'Jours à l’heure / Sup.', '定時・残業日数'],
        'Đi muộn / Về sớm': ['Late / Early Leave', '迟到 / 早退', 'Retard / Départ tôt', '遅刻・早退'],
        'Xuất bảng công CSV': ['Export CSV', '导出考勤 CSV', 'Exporter CSV', 'CSV出力'],
        '📥 Xuất bảng công CSV': ['📥 Export Attendance CSV', '📥 导出考勤表 CSV', '📥 Exporter Pointage CSV', '📥 勤怠CSV出力'],
        'Đúng giờ': ['On Time', '准时', 'À l’heure', '定時'],
        'Đi muộn': ['Late', '迟到', 'En retard', '遅刻'],
        'Về sớm': ['Early Leave', '早退', 'Départ anticipé', '早退'],
        'Tăng ca': ['Overtime', '加班', 'Heures sup.', '残業'],
        'Chưa chấm công': ['Not Clocked In', '未打卡', 'Non pointé', '未打刻'],
        'Đang trong ca': ['On Shift', '在岗中', 'En service', '勤務中'],
        'Đã hoàn tất ca': ['Shift Completed', '已完成班次', 'Service terminé', '勤務完了'],
        'Tài khoản & NV': ['Users & Staff', '账户与员工', 'Utilisateurs', 'ユーザー管理'],
        'Cửa hàng & Map': ['Store & Map', '门店与地图', 'Boutique & Carte', '店舗・マップ'],
        'Khôi phục dữ liệu': ['Reset Data', '恢复数据', 'Réinitialiser', 'データ初期化'],
        'Cài đặt AI': ['AI Settings', 'AI 设置', 'Paramètres IA', 'AI設定'],
        'Trạng thái': ['Status', '状态', 'Statut', 'ステータス'],
        'Thao tác': ['Actions', '操作', 'Actions', '操作'],
        'Lưu': ['Save', '保存', 'Enregistrer', '保存'],
        'Hủy': ['Cancel', '取消', 'Annuler', 'キャンセル'],
        'Xác nhận': ['Confirm', '确认', 'Confirmer', '確認']
    };

    // Bản tra cứu chuẩn hóa chữ thường -> khớp cả chữ HOA / chữ thường / xuống dòng
    var NORM_DICT = {};
    Object.keys(DICT).forEach(function (k) {
        NORM_DICT[k.replace(/\s+/g, ' ').trim().toLowerCase()] = DICT[k];
    });

    var PLACEHOLDER_DICT = {
        'Bạn cần tìm gì? (iPhone 16 Pro Max, MacBook M3, Tivi OLED, Điều hòa...)': [
            'What are you looking for? (iPhone 16 Pro Max, MacBook M3, OLED TV, AC...)',
            '您想找什么？（iPhone 16 Pro Max、MacBook M3、OLED电视、空调...）',
            'Que recherchez-vous ? (iPhone 16 Pro Max, MacBook M3, TV OLED, Clim...)',
            '何をお探しですか？（iPhone 16 Pro Max、MacBook M3、OLEDテレビ、エアコン...）'
        ],
        'Tìm kiếm Tivi, Tủ lạnh, Máy giặt, Điều hòa...': [
            'Search TV, Fridge, Washer, Air Conditioner...',
            '搜索电视、冰箱、洗衣机、空调...',
            'Rechercher TV, Réfrigérateur, Lave-linge, Clim...',
            'テレビ、冷蔵庫、洗濯機、エアコンを検索...'
        ],
        'Nhập câu hỏi hoặc tên sản phẩm...': [
            'Ask a question or enter product name...',
            '输入问题或商品名称...',
            'Posez une question ou saisissez un produit...',
            '質問または商品名を入力...'
        ],
        'Lưu ý cho Shipper (VD: Giao sau 17h, gọi trước khi đến...)': [
            'Note for courier (e.g. Deliver after 5PM, call before arrival...)',
            '配送备注（如：17点后送达、到达前致电...）',
            'Note au livreur (ex: Livrer après 17h, appeler avant...)',
            '配達メモ（例：17時以降希望、到着前に連絡など）'
        ],
        'Nhập mã Free Ship (FREESHIP50K...) hoặc mã giảm giá (GIAM10, FLAREVIP...)': [
            'Enter Free Ship code (FREESHIP50K...) or discount code (GIAM10, FLAREVIP...)',
            '输入免邮码（FREESHIP50K...）或满减优惠码（GIAM10, FLAREVIP...）',
            'Saisir un code Free Ship (FREESHIP50K) ou promo (GIAM10, FLAREVIP)',
            '送料無料コード（FREESHIP50K）または割引コード（GIAM10等）を入力'
        ],
        'Nhập tên đăng nhập, email hoặc SĐT': [
            'Enter username, email or phone',
            '输入用户名、邮箱或手机号',
            'Identifiant, e-mail ou téléphone',
            'ユーザー名・メール・電話番号を入力'
        ],
        'Nhập mật khẩu': ['Enter password', '输入密码', 'Saisir le mot de passe', 'パスワードを入力'],
        'Ghi chú ca làm việc (không bắt buộc)...': ['Shift note (optional)...', '班次备注（可选）...', 'Note de service (facultatif)...', '勤務メモ（任意）...']
    };

    // =========================================================================
    // TẦNG 3: BỘ DỊCH CỤM TỪ SẢN PHẨM / ĐIỆN MÁY / MÔ TẢ (DÀI TRƯỚC, NGẮN SAU)
    // =========================================================================
    var PHRASE_TABLE = [
        ['Động cơ truyền động trực tiếp', ['Direct Drive Motor', '直驱变频电机', 'Moteur Direct Drive', 'ダイレクトドライブモーター']],
        ['Giặt hơi nước diệt khuẩn', ['Steam hygiene wash', '蒸汽除菌洗', 'Lavage vapeur hygiénique', 'スチーム除菌洗浄']],
        ['Trạm sạc tự giặt sấy giẻ & hút rác tự động', ['Auto mop wash, dry & dust-empty dock', '自动洗烘拖布与集尘基站', 'Station lavage, séchage & vidage auto', '自動モップ洗乾＆ゴミ収集ステーション']],
        ['Tự Động Toàn Diện', ['Fully Automatic', '全自动旗舰', '100% Automatique', '全自動モデル']],
        ['Tự Giặt Giẻ', ['Auto Mop Wash', '自动洗拖布', 'Lavage auto', 'モップ自動洗浄']],
        ['Máy Giặt Cửa Ngang', ['Front-Load Washing Machine', '滚筒洗衣机', 'Lave-linge Frontal', 'ドラム式洗濯機']],
        ['Máy Giặt Cửa Trên', ['Top-Load Washing Machine', '波轮洗衣机', 'Lave-linge Top', '縦型洗濯機']],
        ['Máy Giặt Sấy', ['Washer Dryer Combo', '洗烘一体机', 'Lave-linge Séchant', '洗濯乾燥機']],
        ['Máy Sấy Bơm Nhiệt', ['Heat Pump Dryer', '热泵干衣机', 'Sèche-linge Pompe à Chaleur', 'ヒートポンプ乾燥機']],
        ['Tủ Lạnh Side By Side', ['Side-by-Side Refrigerator', '对开门冰箱', 'Réfrigérateur Américain', '観音開き冷蔵庫']],
        ['Tủ Lạnh Nhiều Cửa', ['Multi-Door Refrigerator', '多门冰箱', 'Réfrigérateur Multi-Portes', '多ドア冷蔵庫']],
        ['Tủ Lạnh Ngăn Đá Dưới', ['Bottom-Freezer Refrigerator', '下冷冻冰箱', 'Réfrigérateur Congélateur Bas', '下冷凍冷蔵庫']],
        ['Tủ Lạnh 4 Cánh', ['4-Door Refrigerator', '四门冰箱', 'Réfrigérateur 4 Portes', '4ドア冷蔵庫']],
        ['Tủ Lạnh', ['Refrigerator', '冰箱', 'Réfrigérateur', '冷蔵庫']],
        ['Tủ Đông', ['Freezer', '冷柜', 'Congélateur', '冷凍庫']],
        ['Robot Hút Bụi Lau Nhà', ['Robot Vacuum & Mop', '扫拖一体机器人', 'Robot Aspirateur Laveur', 'お掃除ロボット']],
        ['Robot Hút Bụi', ['Robot Vacuum', '扫地机器人', 'Robot Aspirateur', 'ロボット掃除機']],
        ['Điều Hòa 2 Chiều', ['2-Way Air Conditioner', '冷暖变频空调', 'Climatiseur Réversible', '冷暖房エアコン']],
        ['Điều Hòa 1 Chiều', ['Cooling Air Conditioner', '单冷变频空调', 'Climatiseur Froid Seul', '冷房専用エアコン']],
        ['Điều Hòa', ['Air Conditioner', '空调', 'Climatiseur', 'エアコン']],
        ['Smart Tivi', ['Smart TV', '智能电视', 'Smart TV', 'スマートテレビ']],
        ['Google Tivi', ['Google TV', '谷歌电视', 'Google TV', 'Googleテレビ']],
        ['Bếp Từ Đôi Cao Cấp', ['Premium Dual Induction Cooktop', '高端双头电磁炉', 'Plaque Induction Double', '高級2口IHクッキングヒーター']],
        ['Bếp Từ Đôi', ['Dual Induction Cooktop', '双头电磁炉', 'Plaque Induction Double', '2口IHコンロ']],
        ['Máy Lọc Nước Nóng Lạnh', ['Hot & Cold Water Purifier', '冷热净水器', 'Purificateur d’eau Chaud/Froid', '温冷浄水器']],
        ['Máy Lọc Nước', ['Water Purifier', '净水器', 'Purificateur d’eau', '浄水器']],
        ['Máy Lọc Không Khí', ['Air Purifier', '空气净化器', 'Purificateur d’air', '空気清浄機']],
        ['Nồi Chiên Không Dầu', ['Air Fryer', '空气炸锅', 'Friteuse sans huile', 'ノンフライヤー']],
        ['Nồi Cơm Điện Cao Tần', ['IH Rice Cooker', 'IH 电饭煲', 'Cuiseur à riz IH', 'IH炊飯器']],
        ['Nồi Cơm Điện', ['Rice Cooker', '电饭煲', 'Cuiseur à riz', '炊飯器']],
        ['Máy Rửa Bát', ['Dishwasher', '洗碗机', 'Lave-vaisselle', '食器洗い乾燥機']],
        ['Lò Vi Sóng', ['Microwave Oven', '微波炉', 'Four micro-ondes', '電子レンジ']],
        ['Bình Nóng Lạnh', ['Water Heater', '电热水器', 'Chauffe-eau', '電気給湯器']],
        ['Máy Nước Nóng', ['Water Heater', '热水器', 'Chauffe-eau', '給湯器']],
        ['Máy Sấy Tóc', ['Hair Dryer', '吹风机', 'Sèche-cheveux', 'ヘアドライヤー']],
        ['Bàn Chải Điện', ['Electric Toothbrush', '电动牙刷', 'Brosse à dents électrique', '電動歯ブラシ']],
        ['Máy Cạo Râu', ['Electric Shaver', '电动剃须刀', 'Rasoir électrique', '電気シェーバー']],
        ['Bàn Là Hơi Nước Đứng', ['Standing Garment Steamer', '立式挂烫机', 'Défroisseur vapeur', '衣類スチーマー']],
        ['Nắp Bồn Cầu Thông Minh', ['Smart Bidet Toilet Seat', '智能马桶盖', 'Abattant WC intelligent', '温水洗浄便座']],
        ['Đèn Sưởi Nhà Tắm', ['Bathroom Heater', '浴霸暖风机', 'Chauffage salle de bain', '浴室暖房機']],
        ['Máy Chiếu Di Động', ['Portable Projector', '便携投影仪', 'Projecteur portable', 'ポータブルプロジェクター']],
        ['Máy Chiếu Laser', ['Laser Projector', '激光投影仪', 'Projecteur Laser', 'レーザープロジェクター']],
        ['Máy Chiếu', ['Projector', '投影仪', 'Projecteur', 'プロジェクター']],
        ['Tai Nghe Chụp Tai', ['Over-Ear Headphones', '头戴式耳机', 'Casque circum-aural', 'オーバーイヤーヘッドホン']],
        ['Tai Nghe', ['Earbuds / Headphones', '耳机', 'Écouteurs / Casque', 'イヤホン・ヘッドホン']],
        ['Loa Di Động', ['Portable Speaker', '便携音箱', 'Enceinte portable', 'ポータブルスピーカー']],
        ['Loa Bluetooth', ['Bluetooth Speaker', '蓝牙音箱', 'Enceinte Bluetooth', 'Bluetoothスピーカー']],
        ['Camera An Ninh', ['Security Camera', '安防摄像头', 'Caméra de sécurité', '防犯カメラ']],
        ['Khóa Cửa Thông Minh', ['Smart Door Lock', '智能门锁', 'Serrure connectée', 'スマートロック']],
        ['Lực hút khủng', ['Powerful suction', '超大吸力', 'Aspiration puissante', '強力吸引']],
        ['Giảm sốc chỉ từ', ['Flash price from', '震撼价低至', 'Prix choc dès', '衝撃特価']],
        ['giảm ngay', ['instant off', '立减', 'réduction immédiate', '即時割引']],
        ['chỉ từ', ['from only', '仅售', 'dès', 'より']],
        ['Tặng gói bảo hành chính hãng 2 năm', ['Free 2-year official warranty', '赠2年官方质保', 'Garantie 2 ans offerte', '公式2年保証付き']],
        ['Miễn phí treo tường', ['Free wall-mount setup', '免费挂墙安装', 'Pose murale gratuite', '壁掛け設置無料']],
        ['Miễn phí vận chuyển', ['Free Shipping', '免运费', 'Livraison gratuite', '送料無料']],
        ['Lít', ['Liters', '升', 'Litres', 'リットル']],
        ['Cánh', ['Door', '门', 'Portes', 'ドア']],
        ['Lõi', ['Stages', '级滤芯', 'Étages', '層フィルター']],
        ['Màu Đen', ['Black', '黑色', 'Noir', 'ブラック']],
        ['Màu Trắng', ['White', '白色', 'Blanc', 'ホワイト']],
        ['Màu Bạc', ['Silver', '银色', 'Argent', 'シルバー']],
        ['Màu Xám', ['Gray', '灰色', 'Gris', 'グレー']],
        ['Màu Xanh', ['Blue', '蓝色', 'Bleu', 'ブルー']],
        ['Màu Vàng', ['Gold', '金色', 'Or', 'ゴールド']],
        ['chính hãng', ['Genuine', '官方正品', 'Authentique', '正規品']],
        ['miễn phí', ['Free', '免费', 'Gratuit', '無料']],
        ['ngành hàng', ['categories', '大品类', 'catégories', 'カテゴリー']],
        ['sản phẩm', ['products', '件商品', 'produits', '商品']],
        ['đơn hàng', ['orders', '笔订单', 'commandes', '注文']],
        ['tháng', ['months', '个月', 'mois', 'ヶ月']],
        ['triệu', ['M₫', '百万₫', 'M₫', '百万₫']],
        ['lượt', ['uses', '次', 'utilisations', '回']],
        ['ngày', ['days', '天', 'jours', '日']],
        ['người', ['staff', '人', 'personnes', '名']],
        ['công', ['shifts', '工日', 'journées', '勤務']],
        ['Tết An Khang — Rực Rỡ Pháo Hoa & Ưu Đãi Điện Máy', ['Prosperous Tet — Fireworks & Mega Electronics Deals', '新春安康 — 烟花璀璨家电大促', 'Têt Prospère — Feux d’artifice & Offres Électro', '旧正月セール — 花火＆家電ビッグフェア']],
        ['Lễ Hội Bí Ngô Phát Sáng — Săn Deal Ma Thuật Cực Sốc', ['Glowing Pumpkin Fest — Magical Shock Tech Deals', '南瓜灯狂欢夜 — 魔法特惠科技好物', 'Festival des Citrouilles — Offres Magiques', 'ハロウィン祭 — 魔法の家電スペシャルセール']],
        ['Ánh Trăng Rằm Lung Linh — Đèn Ông Sao Rộn Ràng', ['Radiant Full Moon — Mid-Autumn Lantern Celebration', '中秋月圆灯火璀璨 — 团圆家电好礼', 'Pleine Lune Radieuse — Fête des Lanternes', '中秋の名月 — ランタン輝く団らんセール']],
        ['Mùa Đông Lung Linh Tuyết Trắng & Ánh Đèn Noel', ['Sparkling Winter Snow & Warm Christmas Lights', '梦幻白雪圣诞夜 — 温馨好礼极速达', 'Hiver Scintillant & Lumières de Noël', '白雪とイルミネーションのクリスマスセール']],
        ['Đêm Đầy Sao Huyền Ảo — Không Gian Mua Sắm Đậm Chất Nghệ Thuật', ['Starry Night Enchantment — Art-Inspired Shopping Experience', '梵高星月夜 — 艺术感奢华购物体验', 'Nuit Étoilée — Shopping Inspiré par l’Art', '星月夜の幻想空間 — アートなショッピング体験']],
        ['Ngọt Ngào Quà Tặng Công Nghệ Cho Người Thương', ['Sweet Tech Gifts for Your Loved One', '甜蜜科技好礼献给挚爱', 'Cadeaux Tech pour Votre Moitié', '大切な人へ贈るテックギフト']],
        ['Rạng Rỡ Sắc Hoa — Yêu Chiều Phái Đẹp Mọi Khoảnh Khắc', ['Blooming Beauty — Celebrating Women Every Day', '花开璀璨 — 宠爱女神每一刻', 'Fleurs Éclatantes — Célébrons les Femmes', '華やかな花々 — 女性を称える特別セール']],
        ['Rực Rỡ Sao Vàng — Bùng Nổ Siêu Hội Điện Máy', ['Radiant Gold Stars — Holiday Electronics Mega Fest', '金星闪耀 — 假日家电狂欢大促', 'Étoiles d’Or — Méga Fête Électro', '祝賀ビッグセール — 家電メガフェスタ']],
        ['Tự Hào Việt Nam — Pháo Hoa Lung Linh Rợp Trời', ['Vietnam National Day — Sparkling Fireworks Celebration', '越南国庆盛典 — 绚烂烟花全站特惠', 'Fête Nationale — Feux d’artifice & Promos', '建国記念日 — 花火＆全品特別フェア']],
        ['Ngàn Hoa Hướng Dương — Gửi Trọn Lòng Tri Ân', ['Golden Sunflowers — Heartfelt Gratitude to Teachers', '金色向日葵 — 感恩师恩科技好礼', 'Tournesols d’Or — Hommage aux Enseignants', 'ひまわりと感謝を贈る教師の日セール']],
        ['Cơn Lốc Sale Kim Cương — Tia Chớp Vàng Bùng Nổ', ['Diamond Sale Storm — Electric Gold Mega Deals', '黑五钻石风暴 — 全年最低价狂欢', 'Tempête Black Friday — Méga Réductions', 'ブラックフライデー — 年間最大の衝撃セール']]
    ];

    function hasVietnamese(str) {
        return /[À-ỹà-ỹđĐ]/.test(str);
    }

    function applyRegexPatterns(trimmed, idx) {
        var m;
        if ((m = trimmed.match(/^Đơn hàng #(\d+)$/i))) {
            return ['Order #' + m[1], '订单 #' + m[1], 'Commande #' + m[1], '注文 #' + m[1]][idx];
        }
        if ((m = trimmed.match(/^⚡\s*Khám phá$/i))) {
            return ['⚡ Explore', '⚡ 探索', '⚡ Découvrir', '⚡ 探す'][idx];
        }
        if ((m = trimmed.match(/^Còn (\d+) máy$/i))) {
            return [m[1] + ' left in stock', '仅剩 ' + m[1] + ' 台', m[1] + ' en stock', '残り ' + m[1] + ' 台'][idx];
        }
        if ((m = trimmed.match(/^Còn (\d+)\/(\d+) lượt$/i))) {
            return [m[1] + '/' + m[2] + ' uses left', '剩余 ' + m[1] + '/' + m[2] + ' 次', m[1] + '/' + m[2] + ' restants', '残り ' + m[1] + '/' + m[2] + ' 回'][idx];
        }
        if ((m = trimmed.match(/^(\d+) đủ điều kiện \/ (\d+) đang mở$/i))) {
            return [m[1] + ' eligible / ' + m[2] + ' active', m[1] + ' 可用 / ' + m[2] + ' 进行中', m[1] + ' éligibles / ' + m[2] + ' actifs', m[1] + ' 件利用可 / ' + m[2] + ' 件公開中'][idx];
        }
        if ((m = trimmed.match(/^🎟\s*(\d+) voucher khả dụng$/i)) || (m = trimmed.match(/^(\d+) voucher khả dụng$/i))) {
            return ['🎟 ' + m[1] + ' vouchers available', '🎟 ' + m[1] + ' 张优惠券可用', '🎟 ' + m[1] + ' bons disponibles', '🎟 クーポン ' + m[1] + ' 件'][idx];
        }
        if ((m = trimmed.match(/^🚚\s*(\d+) mã Free Ship(?: khả dụng)?$/i)) || (m = trimmed.match(/^(\d+) mã Free Ship(?: khả dụng)?$/i))) {
            return ['🚚 ' + m[1] + ' Free Ship codes', '🚚 ' + m[1] + ' 张免邮券', '🚚 ' + m[1] + ' codes Free Ship', '🚚 送料無料 ' + m[1] + ' 件'][idx];
        }
        if ((m = trimmed.match(/^Giảm (\d+)%$/i))) {
            return ['Save ' + m[1] + '%', '立减 ' + m[1] + '%', '-' + m[1] + '%', m[1] + '% OFF'][idx];
        }
        if ((m = trimmed.match(/^Giảm ([\d.,]+)\s*₫$/i))) {
            return ['Save ' + m[1] + ' ₫', '立减 ' + m[1] + ' ₫', '-' + m[1] + ' ₫', m[1] + ' ₫ 割引'][idx];
        }
        if ((m = trimmed.match(/^✓\s*Tiết kiệm ngay ([\d.,]+)\s*₫ cho đơn này$/i))) {
            return ['✓ Save ' + m[1] + ' ₫ on this order', '✓ 本单立省 ' + m[1] + ' ₫', '✓ Économisez ' + m[1] + ' ₫ sur cette commande', '✓ この注文で ' + m[1] + ' ₫ お得'][idx];
        }
        if ((m = trimmed.match(/^✓\s*Giảm ngay ([\d.,]+)\s*₫ phí vận chuyển$/i))) {
            return ['✓ Save ' + m[1] + ' ₫ on shipping', '✓ 运费立减 ' + m[1] + ' ₫', '✓ -' + m[1] + ' ₫ sur la livraison', '✓ 送料 ' + m[1] + ' ₫ 割引'][idx];
        }
        if ((m = trimmed.match(/^⚠\s*Mua thêm ([\d.,]+)\s*₫ để áp dụng mã này$/i))) {
            return ['⚠ Spend ' + m[1] + ' ₫ more to unlock', '⚠ 再买 ' + m[1] + ' ₫ 即可使用', '⚠ Ajoutez ' + m[1] + ' ₫ pour débloquer', '⚠ あと ' + m[1] + ' ₫ で利用可能'][idx];
        }
        if ((m = trimmed.match(/^Đơn tối thiểu ([\d.,]+)\s*₫$/i))) {
            return ['Min. spend ' + m[1] + ' ₫', '满 ' + m[1] + ' ₫ 可用', 'Min. ' + m[1] + ' ₫', '最低購入 ' + m[1] + ' ₫'][idx];
        }
        if ((m = trimmed.match(/^Giảm tối đa ([\d.,]+)\s*₫\s*·\s*Đơn tối thiểu ([\d.,]+)\s*₫$/i))) {
            return ['Max off ' + m[1] + ' ₫ · Min. ' + m[2] + ' ₫', '最高减 ' + m[1] + ' ₫ · 满 ' + m[2] + ' ₫', 'Max -' + m[1] + ' ₫ · Min. ' + m[2] + ' ₫', '上限 ' + m[1] + ' ₫・最低 ' + m[2] + ' ₫'][idx];
        }
        if ((m = trimmed.match(/^HSD:\s*(.+)$/i))) {
            return ['Exp: ' + m[1], '有效期：' + m[1], 'Exp. : ' + m[1], '有効期限：' + m[1]][idx];
        }
        if ((m = trimmed.match(/^Đã bán\s+(\d+)$/i))) {
            return ['Sold ' + m[1], '已售 ' + m[1], m[1] + ' vendus', m[1] + ' 点販売'][idx];
        }
        if ((m = trimmed.match(/^\((\d+)đ\)$/i))) {
            return ['(' + m[1] + ' pts)', '(' + m[1] + '分)', '(' + m[1] + ' pts)', '(' + m[1] + 'pt)'][idx];
        }
        if ((m = trimmed.match(/^(\d+)\s+ngày$/i))) {
            return [m[1] + ' days', m[1] + ' 天', m[1] + ' jours', m[1] + ' 日'][idx];
        }
        if ((m = trimmed.match(/^(\d+)\s+công$/i))) {
            return [m[1] + ' shifts', m[1] + ' 工日', m[1] + ' journées', m[1] + ' 勤務'][idx];
        }
        if ((m = trimmed.match(/^(\d+)\s+lượt$/i))) {
            return [m[1] + ' times', m[1] + ' 次', m[1] + ' fois', m[1] + ' 回'][idx];
        }
        if ((m = trimmed.match(/^(\d+)\s+NV$/i))) {
            return [m[1] + ' staff', m[1] + ' 名员工', m[1] + ' employés', m[1] + ' 名'][idx];
        }
        if ((m = trimmed.match(/^(\d+)\s+người$/i))) {
            return [m[1] + ' staff', m[1] + ' 人', m[1] + ' personnes', m[1] + ' 名'][idx];
        }
        return null;
    }

    function applyPhraseFallback(text, idx) {
        if (!hasVietnamese(text)) return text;
        var out = text;
        for (var i = 0; i < PHRASE_TABLE.length; i++) {
            var src = PHRASE_TABLE[i][0];
            var rep = PHRASE_TABLE[i][1][idx];
            if (!rep) continue;
            if (out.toLowerCase().indexOf(src.toLowerCase()) !== -1) {
                var re = new RegExp(src.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'gi');
                out = out.replace(re, rep);
            }
        }
        return out;
    }

    function translateExactOrPattern(raw, lang) {
        if (!raw || lang === 'vi') return raw;
        var idx = LANG_IDX[lang];
        if (idx === undefined) return raw;

        var collapsed = raw.replace(/\s+/g, ' ').trim();
        if (!collapsed) return raw;

        var leadMatch = raw.match(/^\s*/);
        var trailMatch = raw.match(/\s*$/);
        var lead = leadMatch ? leadMatch[0] : '';
        var trail = trailMatch ? trailMatch[0] : '';

        // 1) Khớp chính xác hoặc không phân biệt hoa/thường
        if (DICT[collapsed] && DICT[collapsed][idx]) {
            return lead + DICT[collapsed][idx] + trail;
        }
        var lower = collapsed.toLowerCase();
        if (NORM_DICT[lower] && NORM_DICT[lower][idx]) {
            var hit = NORM_DICT[lower][idx];
            if (collapsed === collapsed.toUpperCase() && /[A-ZÀ-Ỹ]/.test(collapsed) && lang !== 'zh' && lang !== 'ja') {
                hit = hit.toUpperCase();
            }
            return lead + hit + trail;
        }

        // 2) Mẫu động (số lượng, mã đơn, giá tiền, voucher...)
        var regexHit = applyRegexPatterns(collapsed, idx);
        if (regexHit) {
            return lead + regexHit + trail;
        }

        // 3) Bộ dịch cụm từ sản phẩm & câu dài tiếng Việt
        var phraseOut = applyPhraseFallback(collapsed, idx);
        if (phraseOut !== collapsed) {
            return lead + phraseOut + trail;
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

            if (root.querySelectorAll) {
                var inputs = root.querySelectorAll('input[placeholder], textarea[placeholder]');
                var idx = LANG_IDX[lang];
                for (var i = 0; i < inputs.length; i++) {
                    var inp = inputs[i];
                    if (inp.closest && inp.closest('[data-fh-no-i18n="1"]')) continue;
                    if (!origPlaceholderMap.has(inp)) {
                        origPlaceholderMap.set(inp, inp.getAttribute('placeholder') || '');
                    }
                    var origPh = origPlaceholderMap.get(inp);
                    if (lang === 'vi') {
                        if (inp.placeholder !== origPh) inp.placeholder = origPh;
                    } else if (idx !== undefined) {
                        var phHit = PLACEHOLDER_DICT[origPh] && PLACEHOLDER_DICT[origPh][idx];
                        inp.placeholder = phHit || translateExactOrPattern(origPh, lang);
                    }
                }

                // Dịch tooltip title trên nút & liên kết
                var titled = root.querySelectorAll('[title]');
                for (var j = 0; j < titled.length; j++) {
                    var el = titled[j];
                    if (el.closest && el.closest('[data-fh-no-i18n="1"]')) continue;
                    if (!origTitleMap.has(el)) {
                        origTitleMap.set(el, el.getAttribute('title') || '');
                    }
                    var origT = origTitleMap.get(el);
                    if (lang === 'vi') {
                        if (el.title !== origT) el.title = origT;
                    } else {
                        el.title = translateExactOrPattern(origT, lang);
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
            var changed = false;
            for (var i = 0; i < mutations.length; i++) {
                if (mutations[i].type === 'childList' && mutations[i].addedNodes && mutations[i].addedNodes.length > 0) {
                    changed = true;
                    break;
                }
            }
            if (!changed) return;
            clearTimeout(langTimer);
            langTimer = setTimeout(function () {
                translateSubtree(document.body, window.fhGetLang());
            }, 90);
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

    window.fhRetranslatePage = function () {
        var cur = window.fhGetLang();
        if (cur !== 'vi' && document.body) {
            translateSubtree(document.body, cur);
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
        document.querySelectorAll('.fh-picker-menu.open').forEach(function (m) {
            m.classList.remove('open');
        });
        if (!silent && typeof window.fhToast === 'function') {
            var meta = LANG_META[normalized];
            var toastMsg = {
                vi: 'Đã chuyển toàn bộ giao diện sang Tiếng Việt',
                en: 'Switched full interface to English',
                zh: '已将全站界面切换为中文',
                fr: 'Interface complète passée en Français',
                ja: '画面全体を日本語に切り替えました'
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
            // Quét bổ sung sau khi các widget động (Banner lễ hội, Voucher, Slider) khởi tạo xong
            setTimeout(function () {
                if (window.fhGetLang() !== 'vi' && document.body) {
                    translateSubtree(document.body, window.fhGetLang());
                }
            }, 350);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bootLang);
    } else {
        bootLang();
    }
})();
