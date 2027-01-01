/**
 * FlareHub — Hệ Thống Đa Ngôn Ngữ Toàn Trang 100% (VI / EN / ZH / FR / JA)
 * Kết hợp 3 tầng liền mạch:
 *   1) Từ điển tức thì 0ms + mẫu câu động chuẩn ngữ pháp cho toàn bộ UI & Voucher & Checkout & Admin
 *   2) Bộ nhớ đệm localStorage + API dịch theo lô có RAM cache (/api/i18n/translate)
 *      -> Dịch sạch 100% tên sản phẩm, mô tả, biến thể, đánh giá, băng rôn, nút bấm không sót 1 chữ!
 *   3) Dự phòng ngoại tuyến khi mất mạng & khôi phục 100% nguyên bản tiếng Việt khi chọn lại VI.
 */
(function () {
    var LANG_KEY = 'fh_lang';
    var CACHE_PREFIX = 'fh_i18n_v2_';
    var MAX_LOCAL_CACHE = 900;

    var origTextMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origPlaceholderMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origTitleMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origValueMap = typeof WeakMap !== 'undefined' ? new WeakMap() : null;
    var origDocTitle = null;
    var langObserver = null;
    var langTimer = null;
    var isTranslating = false;
    var remoteCacheByLang = {};
    var inFlightByLang = {};

    var LANG_META = {
        vi: { code: 'VI', flag: '🇻🇳', name: 'Tiếng Việt' },
        en: { code: 'EN', flag: '🇬🇧', name: 'English' },
        zh: { code: 'ZH', flag: '🇨🇳', name: '中文' },
        fr: { code: 'FR', flag: '🇫🇷', name: 'Français' },
        ja: { code: 'JA', flag: '🇯🇵', name: '日本語' }
    };
    var LANG_IDX = { en: 0, zh: 1, fr: 2, ja: 3 };

    function loadLocalCache(lang) {
        if (remoteCacheByLang[lang]) return remoteCacheByLang[lang];
        try {
            var raw = localStorage.getItem(CACHE_PREFIX + lang);
            remoteCacheByLang[lang] = raw ? JSON.parse(raw) : {};
        } catch (e) {
            remoteCacheByLang[lang] = {};
        }
        return remoteCacheByLang[lang];
    }

    function saveLocalCache(lang) {
        try {
            var map = remoteCacheByLang[lang] || {};
            var keys = Object.keys(map);
            if (keys.length > MAX_LOCAL_CACHE) {
                var trimmed = {};
                keys.slice(keys.length - MAX_LOCAL_CACHE).forEach(function (k) { trimmed[k] = map[k]; });
                remoteCacheByLang[lang] = trimmed;
            }
            localStorage.setItem(CACHE_PREFIX + lang, JSON.stringify(remoteCacheByLang[lang]));
        } catch (e) {}
    }

    // =========================================================================
    // TẦNG 1: TỪ ĐIỂN GIAO DIỆN TỨC THÌ 0MS (CHUẨN NGỮ PHÁP 4 NGÔN NGỮ)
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
        '⇄ So sánh': ['⇄ Compare', '⇄ 对比', '⇄ Comparer', '⇄ 比較'],
        'Chọn danh mục khác': ['Browse Categories', '切换其他分类', 'Autres catégories', '他のカテゴリー'],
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

        // --- Bộ chọn chủ đề ---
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

        // --- Thông báo giao hàng ---
        'Thông báo giao hàng:': ['Delivery Alert:', '配送通知：', 'Avis de livraison :', '配送のお知らせ：'],
        'đã được giao hoàn thành! Vui lòng xác nhận bạn': ['has been delivered! Please confirm whether you', '已配送完成！请确认您', 'a été livrée ! Veuillez confirmer si vous avez', 'の配達が完了しました！商品を受け取ったか'],
        'đã nhận': ['received', '已收到', 'bien reçu', '受取済み'],
        'hay': ['or', '还是', 'ou', 'または'],
        'chưa nhận được hàng': ['have not received it', '未收到商品', 'non reçu le colis', '未着か'],
        'và đánh giá sản phẩm.': ['and review the product.', '并评价商品。', 'et évaluer le produit.', 'ご確認の上レビューをご投稿ください。'],
        'Xác nhận & Đánh giá ngay': ['Confirm & Review Now', '立即确认并评价', 'Confirmer & Évaluer', '今すぐ確認＆レビュー'],

        // --- Danh mục & Trang chủ ---
        'Tivi & Thiết bị nghe nhìn': ['TV & Audio Visual', '电视与影音设备', 'TV & Audiovisuel', 'テレビ・AV機器'],
        'Tủ lạnh & Tủ đông': ['Refrigerators & Freezers', '冰箱与冷柜', 'Réfrigérateurs & Congélateurs', '冷蔵庫・冷凍庫'],
        'Máy giặt & Máy sấy': ['Washers & Dryers', '洗衣机与干衣机', 'Lave-linge & Sèche-linge', '洗濯機・乾燥機'],
        'Điều hòa & Làm mát': ['Air Conditioners & Cooling', '空调与制冷', 'Climatisation & Refroidissement', 'エアコン・冷房'],
        'Robot & Thiết bị thông minh': ['Robots & Smart Devices', '扫地机与智能设备', 'Robots & Objets Connectés', 'ロボット・スマート機器'],
        'Gia dụng nhà bếp': ['Kitchen Appliances', '厨房电器', 'Électroménager de Cuisine', 'キッチン家電'],
        'Lọc khí & Chăm sóc sức khỏe': ['Air Purifiers & Health', '空气净化与健康', 'Purificateurs & Santé', '空気清浄・健康家電'],
        'An ninh & Nhà thông minh': ['Security & Smart Home', '安防与智能家居', 'Sécurité & Domotique', '防犯・スマートホーム'],
        'Điện thoại & Máy tính bảng': ['Phones & Tablets', '手机与平板电脑', 'Smartphones & Tablettes', 'スマホ・タブレット'],
        'Laptop & Máy tính': ['Laptops & Computers', '笔记本与电脑', 'Ordinateurs & PC Portables', 'ノートPC・パソコン'],
        'Âm thanh & Tai nghe': ['Audio & Headphones', '音频与耳机', 'Audio & Casques', 'オーディオ・イヤホン'],
        'Máy chiếu & Giải trí tại gia': ['Projectors & Home Entertainment', '投影与家庭娱乐', 'Projecteurs & Divertissement', 'プロジェクター・ホームシアター'],
        'Năng lượng & Thiết bị phòng tắm': ['Water Heaters & Bath Tech', '热水器与卫浴设备', 'Chauffe-eau & Salle de bain', '給湯・バスルーム機器'],
        'Thiết bị làm đẹp & Cá nhân': ['Beauty & Personal Care', '美容与个护电器', 'Beauté & Soins Personnels', '美容・パーソナルケア'],
        'Săn Voucher Độc Quyền Hôm Nay': ['Exclusive Vouchers Today', '今日专属优惠券', 'Bons Exclusifs du Jour', '本日限定クーポン'],
        'Lưu mã ngay hoặc chọn trực tiếp tại trang Thanh toán như Shopee': ['Save code now or select directly at Checkout', '立即领取或在结算页直接使用', 'Enregistrez ou appliquez au paiement', '今すぐ保存してお会計時に適用'],
        'Đổi thêm Voucher VIP →': ['Redeem VIP Vouchers →', '兑换更多 VIP 券 →', 'Échanger Bons VIP →', 'VIPクーポンを交換 →'],
        'Lưu mã': ['Save Code', '领取', 'Sauvegarder', '保存'],
        'Đã lưu': ['Saved', '已领取', 'Enregistré', '保存済み'],
        '✓ Đã lưu': ['✓ Saved', '✓ 已领取', '✓ Enregistré', '✓ 保存済み'],
        'Mọi đơn hàng': ['All orders', '全站通用', 'Toutes commandes', '全注文対象'],
        'ĐIỆN MÁY BÁN CHẠY NHẤT': ['BEST-SELLING ELECTRONICS', '热销家电排行榜', 'ÉLECTROMÉNAGER BEST-SELLERS', '人気売れ筋家電'],
        'Bán chạy': ['Best Seller', '热销', 'Top Ventes', '人気'],
        'Cập nhật mỗi ngày · Cam kết chính hãng 100%': ['Updated daily · 100% Genuine Guarantee', '每日更新 · 100% 正品保证', 'Mis à jour chaque jour · 100% Authentique', '毎日更新・100%正規品保証'],
        'ngành hàng chính hãng': ['official categories', '大官方正品品类', 'catégories officielles', '公式カテゴリー'],
        'Bấm chọn nhanh ngành hàng để lọc sản phẩm ngay': ['Click a category to filter products instantly', '点击品类立即筛选商品', 'Cliquez sur une catégorie pour filtrer', 'カテゴリーを選んで即座に絞り込み'],
        '⚡ FLASH SALE GIỜ VÀNG': ['⚡ GOLDEN HOUR FLASH SALE', '⚡ 限时黄金秒杀', '⚡ VENTE FLASH HEURE D’OR', '⚡ タイムセール開催中'],
        'Giá sốc có hạn': ['Limited-Time Deals', '限量特惠', 'Offres limitées', '数量限定特価'],
        'Xem Sản Phẩm →': ['View Product →', '查看商品 →', 'Voir le produit →', '商品を見る →'],
        'Chính hãng FlareHub': ['Official FlareHub', 'FlareHub 官方正品', 'Officiel FlareHub', 'FlareHub正規取扱'],
        '✨ Khám phá ưu đãi lễ hội →': ['✨ Explore Holiday Deals →', '✨ 探索节日特惠 →', '✨ Découvrir les offres festives →', '✨ セール特典を見る →'],
        '▴ Thu gọn': ['▴ Collapse', '▴ 收起', '▴ Réduire', '▴ 折りたたむ'],
        '👁 Mở ảnh lễ hội': ['👁 Show Holiday Art', '👁 展开节日大图', '👁 Afficher l’affiche', '👁 バナーを開く'],
        'Từ': ['From', '低至', 'Dès', '最低'],
        'Chưa có đánh giá': ['No reviews yet', '暂无评价', 'Aucun avis', 'レビューなし'],
        'Tất cả sản phẩm điện máy': ['All Home Electronics', '全部家电商品', 'Tous les produits', 'すべての家電商品'],
        'Lướt chọn danh mục khác': ['Browse Other Categories', '浏览其他分类', 'Autres catégories', '他のカテゴリーを見る'],
        '(Xóa bộ lọc)': ['(Clear filters)', '（清除筛选）', '(Effacer filtres)', '（絞り込み解除）'],
        'Tìm kiếm thiết bị': ['Search Appliances', '搜索设备', 'Rechercher un appareil', '製品を検索'],
        'Danh mục sản phẩm': ['Product Category', '商品分类', 'Catégorie', '商品カテゴリー'],
        'Tất cả danh mục': ['All Categories', '全部分类', 'Toutes catégories', 'すべてのカテゴリー'],
        'Giá tối thiểu (₫)': ['Min Price (₫)', '最低价 (₫)', 'Prix min (₫)', '最低価格 (₫)'],
        'Giá tối đa (₫)': ['Max Price (₫)', '最高价 (₫)', 'Prix max (₫)', '最高価格 (₫)'],
        'Không giới hạn': ['No limit', '不限', 'Sans limite', '上限なし'],
        'Sắp xếp': ['Sort By', '排序方式', 'Trier par', '並び替え'],
        'Nổi bật nhất': ['Most Featured', '综合推荐', 'Les plus populaires', 'おすすめ順'],
        'Giá thấp → cao': ['Price: Low → High', '价格：从低到高', 'Prix croissant', '価格の安い順'],
        'Giá cao → thấp': ['Price: High → Low', '价格：从高到低', 'Prix décroissant', '価格の高い順'],
        'Mới nhất': ['Newest', '最新上架', 'Nouveautés', '新着順'],
        'Lọc': ['Filter', '筛选', 'Filtrer', '絞り込む'],
        'Xóa lọc': ['Reset', '重置', 'Réinitialiser', 'クリア'],
        'Thương hiệu:': ['Brand:', '品牌：', 'Marque :', 'ブランド：'],
        'Khoảng giá nhanh:': ['Quick Price:', '快捷价格：', 'Gamme de prix :', '価格帯：'],
        'Dưới 5 triệu': ['Under 5M ₫', '500万以下', 'Moins de 5M ₫', '500万₫未満'],
        '5 – 10 triệu': ['5M – 10M ₫', '500万–1000万', '5M – 10M ₫', '500万〜1000万₫'],
        '10 – 20 triệu': ['10M – 20M ₫', '1000万–2000万', '10M – 20M ₫', '1000万〜2000万₫'],
        'Trên 20 triệu': ['Over 20M ₫', '2000万以上', 'Plus de 20M ₫', '2000万₫以上'],
        'Kết thúc sau:': ['Ends in:', '距结束：', 'Se termine dans :', '終了まで：'],
        'ĐẠI TIỆC ĐIỆN MÁY 2026': ['2026 MEGA ELECTRONICS SALE', '2026 家电狂欢节', 'MÉGA FÊTE ÉLECTRO 2026', '2026家電メガセール'],
        'Chính Hãng 100%': ['100% Genuine', '100% 官方正品', '100% Authentique', '100%正規品'],
        'Bảo hành 12 - 24 tháng chính hãng': ['12–24 Month Official Warranty', '12-24个月官方保修', 'Garantie officielle 12-24 mois', '公式12〜24ヶ月保証'],
        'Giao Siêu Tốc 2H': ['2H Express Delivery', '2小时极速配送', 'Livraison Express 2H', '2時間スピード配送'],
        'Miễn phí lắp đặt tận nơi': ['Free On-Site Installation', '免费上门安装', 'Installation gratuite à domicile', '無料出張設置'],
        '1 Đổi 1 Trong 30 Ngày': ['30-Day 1-to-1 Exchange', '30天免费换新', 'Échange 1 pour 1 sous 30j', '30日間新品交換'],
        'Lỗi do nhà sản xuất đổi ngay': ['Instant swap for factory defects', '质量问题立即换新', 'Remplacement immédiat défaut usine', '初期不良は即時交換'],
        'Thủ tục tiện lợi duyệt 5 phút': ['Easy 5-min approval', '5分钟快速审批', 'Validation rapide en 5 min', '5分でスピード審査'],
        'Xem trên Google Maps': ['View on Google Maps', '在 Google 地图查看', 'Voir sur Google Maps', 'Googleマップで見る'],
        'Hỗ trợ thanh toán': ['Payment Methods', '支持支付方式', 'Moyens de paiement', 'お支払い方法'],
        'Chính sách bán hàng': ['Store Policies', '购物与售后政策', 'Politiques de vente', '販売ポリシー'],
        'Danh mục thiết bị điện máy': ['Electronics Categories', '家电产品分类', 'Catégories Électroménager', '家電カテゴリー'],
        'Tiếp tục mua sắm': ['Continue Shopping', '继续购物', 'Continuer vos achats', '買い物を続ける'],
        '← Tiếp tục mua sắm': ['← Continue Shopping', '← 继续购物', '← Continuer vos achats', '← 買い物を続ける'],
        'Giỏ hàng của bạn': ['Your Shopping Cart', '您的购物车', 'Votre Panier', 'ショッピングカート'],
        'Sản phẩm': ['Product', '商品', 'Produit', '商品'],
        'Đơn giá': ['Unit Price', '单价', 'Prix unitaire', '単価'],
        'Số lượng': ['Quantity', '数量', 'Quantité', '数量'],
        'Thành tiền': ['Subtotal', '小计', 'Sous-total', '小計'],
        'Chọn': ['Select', '选择', 'Choisir', '選択'],
        'Xóa': ['Remove', '删除', 'Supprimer', '削除'],
        'Xem': ['View', '查看', 'Voir', '見る'],
        'Mua': ['Buy', '购买', 'Acheter', '購入'],
        'Mua ngay': ['Buy Now', '立即购买', 'Acheter maintenant', '今すぐ購入'],
        'Thêm vào giỏ': ['Add to Cart', '加入购物车', 'Ajouter au panier', 'カートに追加'],
        'Thêm vào giỏ hàng': ['Add to Cart', '加入购物车', 'Ajouter au panier', 'カートに追加'],
        'Lưu': ['Save', '保存', 'Enregistrer', '保存'],
        'Sửa': ['Edit', '编辑', 'Modifier', '編集'],
        'Hủy': ['Cancel', '取消', 'Annuler', 'キャンセル'],
        'Gửi': ['Send', '发送', 'Envoyer', '送信'],
        'Đóng': ['Close', '关闭', 'Fermer', '閉じる'],
        'In': ['Print', '打印', 'Imprimer', '印刷'],
        'Kho': ['Stock', '库存', 'Stock', '在庫'],
        'Hết hàng': ['Out of Stock', '已售罄', 'Rupture de stock', '在庫切れ'],
        'Còn hàng': ['In Stock', '有货', 'En stock', '在庫あり'],
        'Miễn phí': ['Free', '免费', 'Gratuit', '無料'],
        'Quay lại': ['Back', '返回', 'Retour', '戻る'],
        'Tiếp tục': ['Continue', '继续', 'Continuer', '次へ'],
        'Xác nhận': ['Confirm', '确认', 'Confirmer', '確認'],
        'Chi tiết': ['Details', '详情', 'Détails', '詳細'],
        'Trạng thái': ['Status', '状态', 'Statut', 'ステータス'],
        'Thao tác': ['Action', '操作', 'Action', '操作'],

        // --- Thanh toán, Giỏ hàng, Voucher gộp ---
        'Gian hàng chính hãng FlareHub Store': ['Official FlareHub Store', 'FlareHub 官方旗舰店', 'Boutique Officielle FlareHub', 'FlareHub公式ストア'],
        '✓ Cam kết 100% Chính hãng & Bảo hành 24 tháng': ['✓ 100% Authentic & 24-Month Warranty', '✓ 100% 正品保证与 24 个月质保', '✓ 100% Authentique & Garantie 24 mois', '✓ 100%正規品＆24ヶ月保証'],
        'FlareHub Express Hỏa Tốc (2 Giờ)': ['FlareHub 2-Hour Express Delivery', 'FlareHub 2小时极速达', 'Livraison Express 2H FlareHub', 'FlareHub 2時間エクスプレス配送'],
        'FlareHub Voucher': ['FlareHub Vouchers', 'FlareHub 优惠券', 'Bons FlareHub', 'FlareHubクーポン'],
        'Chọn FlareHub Voucher': ['Select FlareHub Vouchers', '选择 FlareHub 优惠券', 'Choisir des bons FlareHub', 'FlareHubクーポン選択'],
        'Chọn hoặc nhập mã Voucher': ['Select or Enter Voucher', '选择或输入优惠券', 'Choisir ou saisir un bon', 'クーポンを選択・入力'],
        'Đổi Voucher / Free Ship': ['Change Voucher / Free Ship', '更换优惠券 / 免邮券', 'Changer bon / livraison', 'クーポン・送料無料を変更'],
        'Mã Voucher': ['Voucher Code', '优惠券码', 'Code Promo', 'クーポンコード'],
        'Áp Dụng': ['Apply', '应用', 'Appliquer', '適用'],
        'Đồng Ý': ['Confirm', '确定', 'Confirmer', '決定'],
        'Trở Lại': ['Back', '返回', 'Retour', '戻る'],
        '🚚 Mã Miễn Phí Vận Chuyển (Free Ship) — Chọn tối đa 1 mã': ['🚚 Free Shipping Vouchers — Select up to 1', '🚚 免运费券 — 最多选择1张', '🚚 Codes Livraison Gratuite — Max 1', '🚚 送料無料クーポン — 最大1枚'],
        '🎟 Voucher Giảm Giá Đơn Hàng — Chọn tối đa 1 mã': ['🎟 Order Discount Vouchers — Select up to 1', '🎟 订单满减优惠券 — 最多选择1张', '🎟 Bons de Réduction — Max 1', '🎟 注文割引クーポン — 最大1枚'],
        'Chọn đồng thời 1 Mã Miễn Phí Vận Chuyển (Free Ship) + 1 Voucher Giảm Giá Đơn Hàng ngay trong cùng hộp thoại!': [
            'Combine 1 Free Shipping voucher + 1 Order Discount voucher in one place!',
            '可同时叠加使用 1 张免运费券 + 1 张订单优惠券！',
            'Cumulez 1 code Livraison Gratuite + 1 bon de réduction !',
            '送料無料クーポン1枚＋注文割引クーポン1枚を同時適用できます！'
        ],
        'Phương Thức Thanh Toán': ['Payment Method', '支付方式', 'Mode de paiement', 'お支払い方法'],
        'Thanh toán khi nhận hàng (COD)': ['Cash on Delivery (COD)', '货到付款 (COD)', 'Paiement à la livraison (COD)', '代金引換 (COD)'],
        'Chuyển khoản Online VNPay / VietQR': ['Online Transfer VNPay / VietQR', '在线转账 VNPay / VietQR', 'Virement en ligne VNPay / VietQR', 'オンライン振込 VNPay / VietQR'],
        'Tổng tiền hàng:': ['Items Subtotal:', '商品总额：', 'Sous-total articles :', '商品小計：'],
        'Phí vận chuyển:': ['Shipping Fee:', '运费：', 'Frais de livraison :', '送料：'],
        'Miễn phí vận chuyển (Mã Free Ship):': ['Shipping Discount (Free Ship):', '运费减免（免邮券）：', 'Remise livraison :', '送料割引：'],
        'Voucher giảm giá:': ['Order Voucher Discount:', '订单优惠券折扣：', 'Réduction bon d’achat :', '注文クーポン割引：'],
        'Tổng thanh toán:': ['Grand Total:', '实付总额：', 'Total à payer :', 'お支払い合計：'],
        'ĐẶT HÀNG NGAY': ['PLACE ORDER NOW', '立即下单', 'COMMANDER MAINTENANT', '今すぐ注文する'],
        'Lời nhắn:': ['Note:', '留言：', 'Message :', '備考：'],
        'Hỗ trợ trực tuyến': ['Live Support', '在线客服', 'Support en direct', 'オンラインサポート'],

        // --- Đăng xuất & OTP ---
        'Xác nhận đăng xuất': ['Confirm Sign Out', '确认退出登录', 'Confirmer la déconnexion', 'ログアウトの確認'],
        'Bạn có chắc chắn muốn đăng xuất khỏi tài khoản FlareHub hiện tại không?': [
            'Are you sure you want to sign out of your current FlareHub account?',
            '您确定要退出当前的 FlareHub 账户吗？',
            'Voulez-vous vraiment vous déconnecter de votre compte FlareHub ?',
            '現在のFlareHubアカウントからログアウトしてもよろしいですか？'
        ],
        'Ở lại': ['Stay Signed In', '留在此处', 'Rester connecté', 'キャンセル'],
        'Đăng xuất ngay': ['Sign Out Now', '立即退出', 'Se déconnecter', 'ログアウトする'],

        // --- Quản trị ---
        'Tổng quan': ['Dashboard', '概览仪表盘', 'Tableau de bord', 'ダッシュボード'],
        'Bán hàng': ['Sales', '销售管理', 'Ventes', '販売管理'],
        'Kho & báo cáo': ['Inventory & Reports', '库存与报表', 'Stock & Rapports', '在庫・レポート'],
        'Hệ thống': ['System', '系统设置', 'Système', 'システム'],
        'Tồn kho': ['Inventory', '库存管理', 'Inventaire', '在庫管理'],
        'Doanh thu': ['Revenue', '营收报表', 'Chiffre d’affaires', '売上レポート'],
        'Đánh giá': ['Reviews', '客户评价', 'Avis clients', 'レビュー'],
        'Hỗ trợ KH': ['Support', '客户支持', 'Support client', '顧客サポート'],
        'Lịch lắp đặt': ['Installations', '安装预约', 'Installations', '設置予約'],
        'Tích điểm VIP': ['VIP Loyalty', 'VIP 积分', 'Fidélité VIP', 'VIPポイント'],
        'Giao diện & Chủ đề': ['Themes & Studio', '主题与节日风格', 'Thèmes & Studio', 'テーマ設定'],
        'Chấm công': ['Attendance', '员工考勤', 'Pointage', '勤怠管理'],
        'Tài khoản & NV': ['Users & Staff', '账户与员工', 'Utilisateurs', 'ユーザー管理'],
        'Cửa hàng & Map': ['Store & Map', '门店与地图', 'Boutique & Carte', '店舗・マップ'],
        'Khôi phục dữ liệu': ['Reset Data', '恢复数据', 'Réinitialiser', 'データ初期化'],
        'Cài đặt AI': ['AI Settings', 'AI 设置', 'Paramètres IA', 'AI設定']
    };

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
        'Lưu ý cho Shipper (VD: Giao sau 17h, gọi trước khi đến...)': [
            'Note for courier (e.g. Deliver after 5PM, call before arrival...)',
            '配送备注（如：17点后送达、到达前致电...）',
            'Note au livreur (ex: Livrer après 17h, appeler avant...)',
            '配達メモ（例：17時以降希望、到着前に連絡など）'
        ],
        'Nhập câu hỏi hoặc tên sản phẩm...': [
            'Ask a question or enter product name...',
            '输入问题或商品名称...',
            'Posez une question ou saisissez un produit...',
            '質問または商品名を入力...'
        ]
    };

    // Dự phòng ngoại tuyến CHỈ dùng khi API /api/i18n/translate không kết nối được
    var OFFLINE_PHRASES = [
        ['Máy Giặt Cửa Ngang', ['Front-Load Washer', '滚筒洗衣机', 'Lave-linge Frontal', 'ドラム式洗濯機']],
        ['Tủ Lạnh Side By Side', ['Side-by-Side Refrigerator', '对开门冰箱', 'Réfrigérateur Américain', '観音開き冷蔵庫']],
        ['Tủ Lạnh', ['Refrigerator', '冰箱', 'Réfrigérateur', '冷蔵庫']],
        ['Robot Hút Bụi Lau Nhà', ['Robot Vacuum & Mop', '扫拖一体机器人', 'Robot Aspirateur Laveur', 'お掃除ロボット']],
        ['Điều Hòa', ['Air Conditioner', '空调', 'Climatiseur', 'エアコン']],
        ['Nồi Chiên Không Dầu', ['Air Fryer', '空气炸锅', 'Friteuse sans huile', 'ノンフライヤー']],
        ['Smart Tivi', ['Smart TV', '智能电视', 'Smart TV', 'スマートテレビ']],
        ['Google Tivi', ['Google TV', '谷歌电视', 'Google TV', 'Googleテレビ']]
    ];

    function needsTranslation(str) {
        if (!str) return false;
        // Có ký tự tiếng Việt có dấu hoặc các cụm Việt không dấu phổ biến (Tivi, Luu ma...)
        if (/[À-ỹà-ỹđĐ]/.test(str)) return true;
        if (/\b(Tivi|Lanh|Giat|Dieu hoa)\b/i.test(str)) return true;
        return false;
    }

    function applyRegexPatterns(trimmed, idx) {
        var m;
        if ((m = trimmed.match(/^Đơn hàng #(\d+)$/i))) {
            return ['Order #' + m[1], '订单 #' + m[1], 'Commande #' + m[1], '注文 #' + m[1]][idx];
        }
        if ((m = trimmed.match(/^Từ\s+([\d.,]+\s*₫)$/i))) {
            return ['From ' + m[1], '低至 ' + m[1], 'Dès ' + m[1], m[1] + '〜'][idx];
        }
        if ((m = trimmed.match(/^Đơn từ\s+([\d.,]+\s*₫)$/i))) {
            return ['Min. order ' + m[1], '满 ' + m[1] + ' 可用', 'Min. ' + m[1], m[1] + '以上'][idx];
        }
        if ((m = trimmed.match(/^·\s*Tối đa\s+([\d.,]+\s*₫)$/i))) {
            return ['· Max ' + m[1], '· 最高 ' + m[1], '· Max ' + m[1], '・上限 ' + m[1]][idx];
        }
        if ((m = trimmed.match(/^Còn\s+(\d+)\s+lượt$/i))) {
            return [m[1] + ' uses left', '仅剩 ' + m[1] + ' 次', m[1] + ' restants', '残り ' + m[1] + ' 回'][idx];
        }
        if ((m = trimmed.match(/^Còn\s+(\d+)\/(\d+)\s+lượt$/i))) {
            return [m[1] + '/' + m[2] + ' uses left', '剩余 ' + m[1] + '/' + m[2] + ' 次', m[1] + '/' + m[2] + ' restants', '残り ' + m[1] + '/' + m[2] + ' 回'][idx];
        }
        if ((m = trimmed.match(/^Còn\s+(\d+)\s+máy$/i))) {
            return [m[1] + ' left in stock', '仅剩 ' + m[1] + ' 台', m[1] + ' en stock', '残り ' + m[1] + ' 台'][idx];
        }
        if ((m = trimmed.match(/^(\d+) đủ điều kiện \/ (\d+) đang mở$/i))) {
            return [m[1] + ' eligible / ' + m[2] + ' active', m[1] + ' 可用 / ' + m[2] + ' 进行中', m[1] + ' éligibles / ' + m[2] + ' actifs', m[1] + '件利用可 / ' + m[2] + '件公開中'][idx];
        }
        if ((m = trimmed.match(/^🎟\s*(\d+) voucher khả dụng$/i)) || (m = trimmed.match(/^(\d+) voucher khả dụng$/i))) {
            return ['🎟 ' + m[1] + ' vouchers available', '🎟 ' + m[1] + ' 张优惠券可用', '🎟 ' + m[1] + ' bons disponibles', '🎟 クーポン ' + m[1] + ' 件'][idx];
        }
        if ((m = trimmed.match(/^🚚\s*(\d+) mã Free Ship(?: khả dụng)?$/i)) || (m = trimmed.match(/^(\d+) mã Free Ship(?: khả dụng)?$/i))) {
            return ['🚚 ' + m[1] + ' Free Ship codes', '🚚 ' + m[1] + ' 张免邮券', '🚚 ' + m[1] + ' codes Free Ship', '🚚 送料無料 ' + m[1] + ' 件'][idx];
        }
        if ((m = trimmed.match(/^Giảm\s+(\d+)%$/i))) {
            return ['Save ' + m[1] + '%', '立减 ' + m[1] + '%', '-' + m[1] + '%', m[1] + '% OFF'][idx];
        }
        if ((m = trimmed.match(/^Giảm\s+([\d.,]+)\s*₫$/i))) {
            return ['Save ' + m[1] + ' ₫', '立减 ' + m[1] + ' ₫', '-' + m[1] + ' ₫', m[1] + ' ₫ 割引'][idx];
        }
        if ((m = trimmed.match(/^✓\s*Tiết kiệm ngay ([\d.,]+)\s*₫ cho đơn này$/i))) {
            return ['✓ Save ' + m[1] + ' ₫ on this order', '✓ 本单立省 ' + m[1] + ' ₫', '✓ Économisez ' + m[1] + ' ₫', '✓ ' + m[1] + ' ₫ お得'][idx];
        }
        if ((m = trimmed.match(/^✓\s*Giảm ngay ([\d.,]+)\s*₫ phí vận chuyển$/i))) {
            return ['✓ Save ' + m[1] + ' ₫ on shipping', '✓ 运费立减 ' + m[1] + ' ₫', '✓ -' + m[1] + ' ₫ livraison', '✓ 送料 ' + m[1] + ' ₫ 割引'][idx];
        }
        if ((m = trimmed.match(/^⚠\s*Mua thêm ([\d.,]+)\s*₫ để áp dụng mã này$/i))) {
            return ['⚠ Spend ' + m[1] + ' ₫ more to unlock', '⚠ 再买 ' + m[1] + ' ₫ 即可使用', '⚠ Ajoutez ' + m[1] + ' ₫ pour débloquer', '⚠ あと ' + m[1] + ' ₫ で利用可能'][idx];
        }
        if ((m = trimmed.match(/^🔥\s*Đã bán\s+(\d+)\/(\d+)\s+suất$/i))) {
            return ['🔥 Sold ' + m[1] + '/' + m[2], '🔥 已抢 ' + m[1] + '/' + m[2], '🔥 ' + m[1] + '/' + m[2] + ' vendus', '🔥 ' + m[1] + '/' + m[2] + ' 販売済'][idx];
        }
        if ((m = trimmed.match(/^Đã bán\s+(\d+)$/i))) {
            return ['Sold ' + m[1], '已售 ' + m[1], m[1] + ' vendus', m[1] + ' 点販売'][idx];
        }
        if ((m = trimmed.match(/^⚡\s*Khám phá$/i))) {
            return ['⚡ Explore', '⚡ 探索', '⚡ Découvrir', '⚡ 探す'][idx];
        }
        if ((m = trimmed.match(/^\((\d+)đ\)$/i))) {
            return ['(' + m[1] + ' pts)', '(' + m[1] + '分)', '(' + m[1] + ' pts)', '(' + m[1] + 'pt)'][idx];
        }
        return null;
    }

    function lookupInstant(raw, lang) {
        if (!raw || lang === 'vi') return { hit: true, value: raw };
        var idx = LANG_IDX[lang];
        if (idx === undefined) return { hit: true, value: raw };

        var collapsed = raw.replace(/\s+/g, ' ').trim();
        if (!collapsed) return { hit: true, value: raw };

        var leadMatch = raw.match(/^\s*/);
        var trailMatch = raw.match(/\s*$/);
        var lead = leadMatch ? leadMatch[0] : '';
        var trail = trailMatch ? trailMatch[0] : '';

        // 1) Từ điển chính xác & không phân biệt hoa/thường
        if (DICT[collapsed] && DICT[collapsed][idx]) {
            return { hit: true, value: lead + DICT[collapsed][idx] + trail };
        }
        var lower = collapsed.toLowerCase();
        if (NORM_DICT[lower] && NORM_DICT[lower][idx]) {
            var tr = NORM_DICT[lower][idx];
            if (collapsed === collapsed.toUpperCase() && /[A-ZÀ-Ỹ]/.test(collapsed) && lang !== 'zh' && lang !== 'ja') {
                tr = tr.toUpperCase();
            }
            return { hit: true, value: lead + tr + trail };
        }

        // 2) Mẫu động có số / giá / mã đơn
        var rx = applyRegexPatterns(collapsed, idx);
        if (rx) {
            return { hit: true, value: lead + rx + trail };
        }

        // 3) Cache từ API dịch toàn trang đã lưu sẵn trong localStorage
        var rCache = loadLocalCache(lang);
        if (rCache[collapsed]) {
            return { hit: true, value: lead + rCache[collapsed] + trail };
        }

        // Nếu không có tiếng Việt -> giữ nguyên (số, mã voucher, tên hãng tiếng Anh...)
        if (!needsTranslation(collapsed)) {
            return { hit: true, value: raw };
        }

        return { hit: false, collapsed: collapsed, lead: lead, trail: trail };
    }

    function offlineFallbackTranslate(text, idx) {
        var out = text;
        for (var i = 0; i < OFFLINE_PHRASES.length; i++) {
            var src = OFFLINE_PHRASES[i][0];
            var rep = OFFLINE_PHRASES[i][1][idx];
            if (rep && out.toLowerCase().indexOf(src.toLowerCase()) !== -1) {
                var re = new RegExp(src.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'gi');
                out = out.replace(re, rep);
            }
        }
        return out;
    }

    function requestRemoteBatch(lang, pendingItems) {
        if (!pendingItems || !pendingItems.length || lang === 'vi') return;
        if (typeof fetch !== 'function') return;
        var idx = LANG_IDX[lang];
        if (idx === undefined) return;

        var inFlight = inFlightByLang[lang] || (inFlightByLang[lang] = {});
        var uniqueToFetch = [];
        var seen = {};
        for (var i = 0; i < pendingItems.length; i++) {
            var k = pendingItems[i].collapsed;
            if (!seen[k] && !inFlight[k]) {
                seen[k] = true;
                inFlight[k] = true;
                uniqueToFetch.push(k);
            }
        }
        if (!uniqueToFetch.length) return;

        // Chia lô tối đa 60 chuỗi/lần
        var chunks = [];
        for (var c = 0; c < uniqueToFetch.length; c += 60) {
            chunks.push(uniqueToFetch.slice(c, c + 60));
        }

        chunks.forEach(function (chunk) {
            fetch('/api/i18n/translate', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
                credentials: 'same-origin',
                body: JSON.stringify({ targetLang: lang, texts: chunk })
            })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (data) {
                chunk.forEach(function (k) { delete inFlight[k]; });
                if (!data || !data.ok || !data.translations) return;
                var map = loadLocalCache(lang);
                var gotAny = false;
                Object.keys(data.translations).forEach(function (orig) {
                    var tr = data.translations[orig];
                    if (tr && typeof tr === 'string') {
                        map[orig] = tr;
                        gotAny = true;
                    }
                });
                if (gotAny) {
                    saveLocalCache(lang);
                    if (window.fhGetLang() === lang && document.body) {
                        applyCachedOnly(document.body, lang);
                    }
                }
            })
            .catch(function () {
                chunk.forEach(function (k) { delete inFlight[k]; });
                // Dự phòng ngoại tuyến nhẹ nếu mất mạng
                if (window.fhGetLang() === lang) {
                    isTranslating = true;
                    try {
                        pendingItems.forEach(function (it) {
                            var fb = offlineFallbackTranslate(it.collapsed, idx);
                            if (fb !== it.collapsed) {
                                if (it.kind === 'text' && it.node) it.node.nodeValue = it.lead + fb + it.trail;
                                else if (it.kind === 'placeholder' && it.el) it.el.placeholder = fb;
                                else if (it.kind === 'title' && it.el) it.el.title = fb;
                                else if (it.kind === 'value' && it.el) it.el.value = fb;
                                else if (it.kind === 'docTitle') document.title = fb;
                            }
                        });
                    } finally {
                        isTranslating = false;
                    }
                }
            });
        });
    }

    var SKIP_PARENTS = { SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, CODE: 1, PRE: 1, TEXTAREA: 1 };

    function walkAndTranslate(root, lang, allowRemote) {
        if (!root || !origTextMap) return;
        isTranslating = true;
        var pendingRemote = [];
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
                    var res = lookupInstant(orig, lang);
                    if (res.hit) {
                        if (node.nodeValue !== res.value) node.nodeValue = res.value;
                    } else if (allowRemote) {
                        pendingRemote.push({ kind: 'text', node: node, collapsed: res.collapsed, lead: res.lead, trail: res.trail });
                    }
                }
            }

            if (root.querySelectorAll) {
                var idx = LANG_IDX[lang];
                var inputs = root.querySelectorAll('input[placeholder], textarea[placeholder]');
                for (var i = 0; i < inputs.length; i++) {
                    var inp = inputs[i];
                    if (inp.closest && inp.closest('[data-fh-no-i18n="1"]')) continue;
                    if (!origPlaceholderMap.has(inp)) {
                        origPlaceholderMap.set(inp, inp.getAttribute('placeholder') || '');
                    }
                    var origPh = origPlaceholderMap.get(inp);
                    if (lang === 'vi') {
                        if (inp.placeholder !== origPh) inp.placeholder = origPh;
                    } else if (idx !== undefined && origPh) {
                        var phHit = PLACEHOLDER_DICT[origPh] && PLACEHOLDER_DICT[origPh][idx];
                        if (phHit) {
                            inp.placeholder = phHit;
                        } else {
                            var phRes = lookupInstant(origPh, lang);
                            if (phRes.hit) inp.placeholder = phRes.value;
                            else if (allowRemote) pendingRemote.push({ kind: 'placeholder', el: inp, collapsed: phRes.collapsed, lead: '', trail: '' });
                        }
                    }
                }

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
                    } else if (origT) {
                        var tRes = lookupInstant(origT, lang);
                        if (tRes.hit) el.title = tRes.value;
                        else if (allowRemote) pendingRemote.push({ kind: 'title', el: el, collapsed: tRes.collapsed, lead: '', trail: '' });
                    }
                }

                if (origValueMap) {
                    var btnInputs = root.querySelectorAll('input[type="submit"][value], input[type="button"][value]');
                    for (var bi = 0; bi < btnInputs.length; bi++) {
                        var binp = btnInputs[bi];
                        if (binp.closest && binp.closest('[data-fh-no-i18n="1"]')) continue;
                        if (!origValueMap.has(binp)) {
                            origValueMap.set(binp, binp.value || '');
                        }
                        var origV = origValueMap.get(binp);
                        if (lang === 'vi') {
                            if (binp.value !== origV) binp.value = origV;
                        } else if (origV) {
                            var vRes = lookupInstant(origV, lang);
                            if (vRes.hit) binp.value = vRes.value;
                            else if (allowRemote) pendingRemote.push({ kind: 'value', el: binp, collapsed: vRes.collapsed, lead: '', trail: '' });
                        }
                    }
                }
            }

            // Dịch cả tiêu đề tab trình duyệt (document.title)
            if (root === document.body && document.title) {
                if (origDocTitle === null) origDocTitle = document.title;
                if (lang === 'vi') {
                    if (document.title !== origDocTitle) document.title = origDocTitle;
                } else {
                    var dtRes = lookupInstant(origDocTitle, lang);
                    if (dtRes.hit) document.title = dtRes.value;
                    else if (allowRemote) pendingRemote.push({ kind: 'docTitle', collapsed: dtRes.collapsed, lead: '', trail: '' });
                }
            }
        } catch (e) {
            // ignore DOM mutation race
        } finally {
            isTranslating = false;
        }

        if (allowRemote && pendingRemote.length) {
            requestRemoteBatch(lang, pendingRemote);
        }
    }

    function applyCachedOnly(root, lang) {
        walkAndTranslate(root, lang, false);
    }

    function translateSubtree(root, lang) {
        walkAndTranslate(root, lang, true);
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
            }, 110);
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
                en: 'Switched full storefront & products to English',
                zh: '已将全站界面与商品完整切换为中文',
                fr: 'Site complet et produits passés en Français',
                ja: 'サイト全体と商品を日本語に切り替えました'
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
            setTimeout(function () {
                if (window.fhGetLang() !== 'vi' && document.body) {
                    translateSubtree(document.body, window.fhGetLang());
                }
            }, 400);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bootLang);
    } else {
        bootLang();
    }
})();
