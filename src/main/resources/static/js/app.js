/**
 * FlareHub — Client Helper Script (Vanilla JavaScript)
 * Đảm bảo tương thích mọi trình duyệt, không phụ thuộc thư viện ngoài.
 */
(function () {
    // Helper lấy CSRF token thống nhất cho mọi yêu cầu fetch POST
    window.fhGetCsrf = function () {
        var el = document.getElementById('fhGlobalCsrfToken')
            || document.querySelector('input[name="_csrf"]');
        if (el && el.value) {
            return {
                token: el.value,
                headerName: el.getAttribute('data-header') || 'X-CSRF-TOKEN',
                paramName: el.getAttribute('data-param') || '_csrf'
            };
        }
        return { token: '', headerName: 'X-CSRF-TOKEN', paramName: '_csrf' };
    };

    // ======================================================================
    // 0A. HỆ THỐNG 12 CHỦ ĐỀ NGÀY LỄ & NGHỆ THUẬT + CHẾ ĐỘ SÁNG / TỐI ĐỘC LẬP
    //     + NÚT LƯU CÁ NHÂN + ĐỒNG BỘ GIAO DIỆN TOÀN HỆ THỐNG TỪ ADMIN
    //     + BỘ BẢO VỆ ĐỘ TƯƠNG PHẢN WCAG 2.1 (KHÔNG BAO GIỜ MỜ CHỮ!)
    // ======================================================================
    (function initThemeManager() {
        var OVERRIDE_KEY = 'fh_user_theme_override';
        var LEGACY_KEY = 'fh_theme';
        var contrastObserver = null;
        var contrastTimer = null;
        var isAuditing = false;
        var draftState = null; // { theme, mode, dirty }
        var lastGlobalVersion = null;

        var THEME_META = {
            default: {
                ico: '🏠', label: 'Mặc định', full: 'Mặc định FlareHub', effect: 'none',
                art: '', garland: 'none', canvasMode: 'none',
                badge: '', headline: '', sub: ''
            },
            tet2027: {
                ico: '🧧', label: 'Tết 2027', full: 'Tết Đinh Mùi 2027', effect: 'tet',
                art: '/images/themes/tet2027.jpg', artLight: '/images/themes/tet2027-light.jpg', garland: 'tet-lanterns', canvasMode: 'fireworks-tet',
                badge: '🧧 XUÂN ĐINH MÙI 2027 · PHÚ QUÝ AN KHANG',
                headline: 'Tết Rực Rỡ Pháo Hoa — Đại Tiệc Lì Xì Điện Máy',
                sub: 'Hoa mai vàng · Hoa đào thắm · Lồng đèn đoàn viên — Săn ưu đãi đầu xuân giảm sâu & giao siêu tốc 2H!'
            },
            valentine: {
                ico: '💝', label: 'Valentine', full: 'Valentine 14/2', effect: 'hearts',
                art: '/images/themes/valentine.jpg', artLight: '/images/themes/valentine-light.jpg', garland: 'hearts-lights', canvasMode: 'floating-hearts',
                badge: '💝 HAPPY VALENTINE 14/02 · MÙA YÊU THƯƠNG',
                headline: 'Ngọt Ngào Quà Tặng Công Nghệ Cho Người Thương',
                sub: 'Hoa hồng rực rỡ · Trái tim pha lê lấp lánh — Gửi trọn yêu thương cùng ưu đãi cặp đôi độc quyền FlareHub!'
            },
            women83: {
                ico: '🌷', label: '8/3 · 20/10', full: 'Quốc tế Phụ nữ 8/3 & 20/10', effect: 'flowers',
                art: '/images/themes/women83.jpg', artLight: '/images/themes/women83-light.jpg', garland: 'floral-lights', canvasMode: 'petals-pink',
                badge: '🌷 TÔN VINH PHÁI ĐẸP · 08/03 & 20/10',
                headline: 'Rạng Rỡ Sắc Hoa — Yêu Chiều Phái Đẹp Mọi Khoảnh Khắc',
                sub: 'Tulip hồng phấn · Hoa anh đào lung linh — Trợ giá thiết bị nhà bếp thông minh & chăm sóc sắc đẹp chính hãng!'
            },
            april30: {
                ico: '🇻🇳', label: '30/4 · 1/5', full: 'Đại lễ 30/4 & 1/5', effect: 'stars',
                art: '/images/themes/april30.jpg', artLight: '/images/themes/april30-light.jpg', garland: 'star-lights', canvasMode: 'fireworks-gold',
                badge: '🇻🇳 MỪNG ĐẠI LỄ 30/04 & QUỐC TẾ LAO ĐỘNG 01/05',
                headline: 'Rực Rỡ Sao Vàng — Bùng Nổ Siêu Hội Điện Máy',
                sub: 'Pháo hoa hân hoan · Dải lụa vàng son — Nghỉ lễ thảnh thơi, nâng cấp Tivi & Điều hòa chính hãng giảm sốc!'
            },
            midautumn: {
                ico: '🏮', label: 'Trung Thu', full: 'Tết Trung Thu (Rằm tháng 8)', effect: 'lanterns',
                art: '/images/themes/midautumn.jpg', artLight: '/images/themes/midautumn-light.jpg', garland: 'midautumn-lanterns', canvasMode: 'sky-lanterns',
                badge: '🏮 ĐÊM HỘI TRĂNG RẰM · TẾT ĐOÀN VIÊN',
                headline: 'Ánh Trăng Rằm Lung Linh — Đèn Ông Sao Rộn Ràng',
                sub: 'Đèn lồng Hội An · Đèn trời ước nguyện — Sắm Tivi, Loa & Gia dụng sum vầy trọn vẹn bên gia đình!'
            },
            national92: {
                ico: '🎆', label: '2/9', full: 'Quốc Khánh 2/9', effect: 'fireworks',
                art: '/images/themes/national92.jpg', artLight: '/images/themes/national92-light.jpg', garland: 'star-lights', canvasMode: 'fireworks-gold',
                badge: '🎆 MỪNG QUỐC KHÁNH VIỆT NAM 02/09',
                headline: 'Tự Hào Việt Nam — Pháo Hoa Lung Linh Rợp Trời',
                sub: 'Rực rỡ sắc đỏ sao vàng — Đại tiệc ưu đãi toàn sàn FlareHub · Hỗ trợ trả góp 0% duyệt nhanh!'
            },
            halloween: {
                ico: '🎃', label: 'Halloween', full: 'Halloween 31/10', effect: 'halloween',
                art: '/images/themes/halloween.jpg', artLight: '/images/themes/halloween-light.jpg', garland: 'halloween-pumpkins', canvasMode: 'halloween-magic',
                badge: '🎃 ĐÊM HỘI HALLOWEEN 31/10 · TRICK OR TREAT',
                headline: 'Lễ Hội Bí Ngô Phát Sáng — Săn Deal Ma Thuật Cực Sốc',
                sub: 'Bí ngô lung linh · Trăng rằm huyền bí · Đom đóm phép thuật — Mở khóa loạt Voucher giảm sâu đêm hội!'
            },
            teacher2011: {
                ico: '📚', label: '20/11', full: 'Ngày Nhà giáo Việt Nam 20/11', effect: 'flowers',
                art: '/images/themes/teacher2011.jpg', artLight: '/images/themes/teacher2011-light.jpg', garland: 'floral-lights', canvasMode: 'petals-gold',
                badge: '📚 TRI ÂN NGÀY NHÀ GIÁO VIỆT NAM 20/11',
                headline: 'Ngàn Hoa Hướng Dương — Gửi Trọn Lòng Tri Ân',
                sub: 'Ánh đèn ấm áp · Sắc hoa rạng ngời — Quà tặng công nghệ & gia dụng tinh tế dành tặng thầy cô!'
            },
            blackfriday: {
                ico: '⚡', label: 'Black Friday', full: 'Black Friday · Siêu Sale', effect: 'fireworks',
                art: '/images/themes/blackfriday.jpg', artLight: '/images/themes/blackfriday-light.jpg', garland: 'gold-sparks', canvasMode: 'bf-sparks',
                badge: '⚡ BLACK FRIDAY MEGA SALE · GIẢM ĐỈNH NÓC',
                headline: 'Cơn Lốc Sale Kim Cương — Tia Chớp Vàng Bùng Nổ',
                sub: 'Hộp quà ánh kim · Pháo sáng rực rỡ — Chớp ngay cơ hội săn điện máy cao cấp giá tốt nhất năm!'
            },
            christmas: {
                ico: '🎄', label: 'Giáng Sinh', full: 'Giáng Sinh Noel 24/12', effect: 'snow',
                art: '/images/themes/christmas.jpg', artLight: '/images/themes/christmas-light.jpg', garland: 'xmas-lights', canvasMode: 'snowfall',
                badge: '🎄 MERRY CHRISTMAS 24/12 · GIÁNG SINH AN LÀNH',
                headline: 'Mùa Đông Lung Linh Tuyết Trắng & Ánh Đèn Noel',
                sub: 'Cây thông phủ tuyết · Dây đèn lấp lánh · Cực quang huyền ảo — Quà Giáng Sinh ấm áp giao hỏa tốc tận nhà!'
            },
            vangogh: {
                ico: '🎨', label: 'Van Gogh', full: 'Van Gogh — Đêm Đầy Sao', effect: 'vangogh',
                art: '/images/themes/vangogh.jpg', artLight: '/images/themes/vangogh-light.jpg', garland: 'vangogh-stars', canvasMode: 'vangogh-swirl',
                badge: '🎨 PHONG CÁCH NGHỆ THUẬT · THE STARRY NIGHT (1889)',
                headline: 'Đêm Đầy Sao Huyền Ảo — Không Gian Mua Sắm Đậm Chất Nghệ Thuật',
                sub: 'Nét cọ sơn dầu xanh coban · Vầng trăng khuyết vàng rực — Kết hợp tuyệt tác hội họa & công nghệ đỉnh cao!'
            },
            custom: {
                ico: '🎛️', label: 'Tùy chỉnh', full: 'Chủ đề Tùy chỉnh Admin', effect: 'none',
                art: '', garland: 'gold-sparks', canvasMode: 'none',
                badge: '🎛️ CHỦ ĐỀ ĐẶC BIỆT FLAREHUB',
                headline: 'Không Gian Lễ Hội Tùy Chỉnh Độc Quyền',
                sub: 'Trải nghiệm giao diện sự kiện đặc biệt do cửa hàng FlareHub thiết kế riêng!'
            }
        };
        var activeCanvasRaf = null;
        var activeCanvasResize = null;
        var SHOWCASE_COLLAPSE_KEY = 'fh_showcase_collapsed_theme';

        var SKIP_TAGS = {
            SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, SVG: 1, PATH: 1, CIRCLE: 1,
            RECT: 1, LINE: 1, POLYLINE: 1, POLYGON: 1, IMG: 1, IFRAME: 1,
            CANVAS: 1, BR: 1, HR: 1, META: 1, LINK: 1, OPTION: 1, HEAD: 1
        };

        function normalizeTheme(theme) {
            if (theme === 'light' || theme === 'dark') return 'default';
            return THEME_META[theme] ? theme : 'default';
        }
        function normalizeMode(mode) {
            return mode === 'dark' ? 'dark' : 'light';
        }
        function isDarkActive() {
            return document.documentElement.getAttribute('data-theme-mode') === 'dark';
        }

        function getGlobalConfig() {
            var g = window.__FH_GLOBAL_THEME__ || {};
            return {
                theme: normalizeTheme(g.theme || 'default'),
                mode: normalizeMode(g.mode || 'light'),
                banner: g.banner || '',
                customPrimary: g.customPrimary || '#D70018',
                customAccent: g.customAccent || '#F59E0B',
                customEffect: g.customEffect || 'none',
                version: g.version || 1
            };
        }

        function readUserOverride() {
            try {
                var raw = localStorage.getItem(OVERRIDE_KEY);
                if (raw) {
                    var parsed = JSON.parse(raw);
                    if (parsed && parsed.theme) {
                        return {
                            theme: normalizeTheme(parsed.theme),
                            mode: normalizeMode(parsed.mode)
                        };
                    }
                }
            } catch (e) {}
            return null;
        }

        function getEffectiveSaved() {
            var ov = readUserOverride();
            var g = getGlobalConfig();
            if (ov) {
                return {
                    theme: ov.theme,
                    mode: ov.mode,
                    isPersonal: true,
                    banner: g.banner,
                    customPrimary: g.customPrimary,
                    customAccent: g.customAccent,
                    customEffect: g.customEffect
                };
            }
            return {
                theme: g.theme,
                mode: g.mode,
                isPersonal: false,
                banner: g.banner,
                customPrimary: g.customPrimary,
                customAccent: g.customAccent,
                customEffect: g.customEffect
            };
        }

        function parseRgba(str) {
            if (!str || str === 'transparent') return null;
            var m = String(str).match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/i);
            if (!m) return null;
            return {
                r: Number(m[1]),
                g: Number(m[2]),
                b: Number(m[3]),
                a: m[4] !== undefined ? Number(m[4]) : 1
            };
        }

        function extractFirstColorFromGradient(bgImg) {
            if (!bgImg || bgImg === 'none' || bgImg.indexOf('gradient') === -1) return null;
            var m = bgImg.match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/i);
            if (!m) return null;
            var a = m[4] !== undefined ? Number(m[4]) : 1;
            if (a < 0.35) return null;
            return { r: Number(m[1]), g: Number(m[2]), b: Number(m[3]) };
        }

        function relLum(r, g, b) {
            var ch = [r / 255, g / 255, b / 255];
            for (var i = 0; i < 3; i++) {
                ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
            }
            return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
        }

        function contrastRatio(l1, l2) {
            var hi = Math.max(l1, l2);
            var lo = Math.min(l1, l2);
            return (hi + 0.05) / (lo + 0.05);
        }

        function getEffectiveBg(el) {
            var layers = [];
            var base = { r: 11, g: 17, b: 32 }; // #0B1120
            var cur = el;
            while (cur && cur.nodeType === 1) {
                var cs = window.getComputedStyle(cur);
                var bgc = parseRgba(cs.backgroundColor);
                if (bgc && bgc.a > 0.02) {
                    if (bgc.a >= 0.98) {
                        base = { r: bgc.r, g: bgc.g, b: bgc.b };
                        break;
                    }
                    layers.push(bgc);
                }
                var grad = extractFirstColorFromGradient(cs.backgroundImage);
                if (grad) {
                    base = grad;
                    break;
                }
                cur = cur.parentElement;
            }
            var r = base.r, g = base.g, b = base.b;
            for (var i = layers.length - 1; i >= 0; i--) {
                var la = layers[i].a;
                r = layers[i].r * la + r * (1 - la);
                g = layers[i].g * la + g * (1 - la);
                b = layers[i].b * la + b * (1 - la);
            }
            return { r: Math.round(r), g: Math.round(g), b: Math.round(b) };
        }

        function boostColorForDarkBg(r, g, b) {
            var max = Math.max(r, g, b);
            var min = Math.min(r, g, b);
            // Màu xám / đen trung tính -> Trắng sáng #F1F5F9 (tương phản ~13.5:1)
            if (max - min < 32) return '#F1F5F9';
            // Đỏ / Hồng đậm -> San hô sáng #FF7A88
            if (r >= g + 30 && r >= b + 30) return '#FF7A88';
            // Xanh lá đậm -> Ngọc lục bảo sáng #6EE7B7
            if (g >= r + 15 && g >= b + 10) return '#6EE7B7';
            // Xanh dương đậm -> Xanh trời sáng #93C5FD
            if (b >= r + 24 && b >= g) return '#93C5FD';
            // Vàng / Cam nâu đậm -> Vàng hổ phách sáng #FCD34D
            if (r > 110 && g > 55 && b < 95) return '#FCD34D';
            // Tím / Chàm đậm -> Tím oải hương sáng #C4B5FD
            if (r > 65 && b > 95 && g < r && g < b) return '#C4B5FD';
            return '#F1F5F9';
        }

        function hasDirectText(el) {
            var tag = el.tagName;
            if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return true;
            var nodes = el.childNodes;
            for (var i = 0; i < nodes.length; i++) {
                if (nodes[i].nodeType === 3 && nodes[i].nodeValue && nodes[i].nodeValue.trim().length > 0) {
                    return true;
                }
            }
            return false;
        }

        function isPreservedSubtree(el) {
            if (!el || !el.closest) return false;
            return !!el.closest('.fh-paper-preserve, .inv-sheet, .receipt-sheet, .wheel-disc, .wheel-wrap, .fh-theme-toggle');
        }

        function auditElement(el) {
            if (!el || el.nodeType !== 1 || SKIP_TAGS[el.tagName]) return;
            if (!hasDirectText(el)) return;
            if (isPreservedSubtree(el)) return;

            var cs = window.getComputedStyle(el);
            if (!cs || cs.display === 'none' || cs.visibility === 'hidden') return;

            var fg = parseRgba(cs.color);
            if (!fg) return;
            var bg = getEffectiveBg(el);
            var lBg = relLum(bg.r, bg.g, bg.b);
            var lFg = relLum(fg.r, fg.g, fg.b);
            var ratio = contrastRatio(lBg, lFg);

            // Nền tối: yêu cầu độ tương phản >= 5.0 và chữ không quá tối
            if (lBg < 0.28) {
                if (ratio < 5.0 || lFg < 0.28) {
                    var target = boostColorForDarkBg(fg.r, fg.g, fg.b);
                    if (!el.dataset.fhDarkBoosted) {
                        el.dataset.fhOrigColor = el.style.getPropertyValue('color') || '';
                        el.dataset.fhOrigPrio = el.style.getPropertyPriority('color') || '';
                        el.dataset.fhDarkBoosted = '1';
                    }
                    el.style.setProperty('color', target, 'important');
                }
            } else if (lBg > 0.55) {
                // Nền sáng nổi (nhãn vàng VIP, hộp ảnh trắng...): bảo đảm chữ đậm sắc nét
                if (ratio < 4.5) {
                    if (!el.dataset.fhDarkBoosted) {
                        el.dataset.fhOrigColor = el.style.getPropertyValue('color') || '';
                        el.dataset.fhOrigPrio = el.style.getPropertyPriority('color') || '';
                        el.dataset.fhDarkBoosted = '1';
                    }
                    el.style.setProperty('color', '#111827', 'important');
                }
            }
        }

        window.fhAuditDarkContrast = function (rootEl) {
            if (!isDarkActive() || isAuditing) return;
            var root = rootEl || document.body;
            if (!root) return;
            isAuditing = true;
            try {
                if (root.nodeType === 1) auditElement(root);
                var list = root.querySelectorAll ? root.querySelectorAll('*') : [];
                for (var i = 0; i < list.length; i++) {
                    auditElement(list[i]);
                }
            } catch (e) {
                // Bỏ qua lỗi không nghiêm trọng trên node đã gỡ
            } finally {
                isAuditing = false;
            }
        };

        window.fhRestoreLightContrast = function () {
            isAuditing = true;
            try {
                var boosted = document.querySelectorAll('[data-fh-dark-boosted="1"]');
                for (var i = 0; i < boosted.length; i++) {
                    var el = boosted[i];
                    var orig = el.dataset.fhOrigColor || '';
                    var prio = el.dataset.fhOrigPrio || '';
                    if (orig) {
                        el.style.setProperty('color', orig, prio);
                    } else {
                        el.style.removeProperty('color');
                    }
                    delete el.dataset.fhDarkBoosted;
                    delete el.dataset.fhOrigColor;
                    delete el.dataset.fhOrigPrio;
                }
            } catch (e) {
                // ignore
            } finally {
                isAuditing = false;
            }
        };

        function stopAmbientCanvas() {
            if (activeCanvasRaf) {
                cancelAnimationFrame(activeCanvasRaf);
                activeCanvasRaf = null;
            }
            if (activeCanvasResize) {
                window.removeEventListener('resize', activeCanvasResize);
                activeCanvasResize = null;
            }
            var oldCanvas = document.getElementById('fhAmbientCanvas');
            if (oldCanvas) oldCanvas.remove();
        }

        function resolveCanvasMode(theme, customEffect) {
            if (theme === 'custom') {
                var effMap = {
                    tet: 'fireworks-tet',
                    hearts: 'floating-hearts',
                    flowers: 'petals-pink',
                    stars: 'fireworks-gold',
                    lanterns: 'sky-lanterns',
                    fireworks: 'fireworks-gold',
                    halloween: 'halloween-magic',
                    snow: 'snowfall',
                    vangogh: 'vangogh-swirl'
                };
                return effMap[customEffect] || 'none';
            }
            var meta = THEME_META[theme] || THEME_META.default;
            return meta.canvasMode || 'none';
        }

        function buildGarlandHtml(garlandType) {
            if (!garlandType || garlandType === 'none') return '';
            var items = [];
            var count = 12;
            for (var i = 0; i < count; i++) {
                var delay = ((i * 0.27) % 2.4).toFixed(2) + 's';
                var drop = (i % 2 === 0 ? 4 : 11) + 'px';
                if (garlandType === 'halloween-pumpkins') {
                    var isPump = (i % 2 === 0);
                    var hSvg = isPump
                        ? '<svg class="fh-g-svg fh-g-pumpkin" viewBox="0 0 40 40"><path d="M20 4 C20 1 24 1 25 4" stroke="#4ADE80" stroke-width="2.5" fill="none" stroke-linecap="round"/><ellipse cx="20" cy="23" rx="15" ry="12" fill="#F97316" stroke="#C2410C" stroke-width="1.5"/><ellipse cx="20" cy="23" rx="8" ry="12" fill="#FB923C" opacity="0.55"/><polygon points="13,18 17,21 12,22" fill="#FEF08A"/><polygon points="27,18 23,21 28,22" fill="#FEF08A"/><path d="M12 26 Q20 33 28 26 L25 29 L22 27 L20 30 L18 27 L15 29 Z" fill="#FEF08A"/></svg>'
                        : '<svg class="fh-g-svg fh-g-bat" viewBox="0 0 40 28"><path d="M20 16 C15 8 7 6 2 12 C6 13 8 16 7 20 C11 17 15 18 17 22 L20 19 L23 22 C25 18 29 17 33 20 C32 16 34 13 38 12 C33 6 25 8 20 16 Z" fill="#A855F7" stroke="#FDE047" stroke-width="1"/><circle cx="17.5" cy="14" r="1.3" fill="#FEF08A"/><circle cx="22.5" cy="14" r="1.3" fill="#FEF08A"/></svg>';
                    items.push('<span class="fh-g-item" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + hSvg + '</span>');
                } else if (garlandType === 'midautumn-lanterns') {
                    var isStar = (i % 2 === 1);
                    var pal = ['#EF4444', '#F59E0B', '#EC4899', '#14B8A6', '#8B5CF6'];
                    var col = pal[i % pal.length];
                    var mSvg = isStar
                        ? '<svg class="fh-g-svg fh-g-star-lantern" viewBox="0 0 40 46"><line x1="20" y1="0" x2="20" y2="7" stroke="#FDE047" stroke-width="1.8"/><polygon points="20,6 24,16 35,16 26,23 29,34 20,27 11,34 14,23 5,16 16,16" fill="#FACC15" stroke="#DC2626" stroke-width="1.6"/><circle cx="20" cy="21" r="4" fill="#FFFBEB"/><line x1="20" y1="33" x2="20" y2="44" stroke="#F59E0B" stroke-width="2"/></svg>'
                        : '<svg class="fh-g-svg fh-g-silk-lantern" viewBox="0 0 36 46"><line x1="18" y1="0" x2="18" y2="6" stroke="#FDE047" stroke-width="1.6"/><rect x="13" y="6" width="10" height="3" rx="1" fill="#FBBF24"/><ellipse cx="18" cy="20" rx="12" ry="11" fill="' + col + '" stroke="#FDE047" stroke-width="1.3"/><ellipse cx="18" cy="20" rx="5.5" ry="11" fill="rgba(255,255,255,0.22)"/><rect x="13" y="31" width="10" height="3" rx="1" fill="#FBBF24"/><line x1="18" y1="34" x2="18" y2="44" stroke="#FDE047" stroke-width="2"/></svg>';
                    items.push('<span class="fh-g-item" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + mSvg + '</span>');
                } else if (garlandType === 'tet-lanterns') {
                    var isFlower = (i % 3 === 1);
                    var tSvg = isFlower
                        ? '<svg class="fh-g-svg fh-g-blossom" viewBox="0 0 36 36"><circle cx="18" cy="10" r="6" fill="#FDE047"/><circle cx="26" cy="16" r="6" fill="#FACC15"/><circle cx="23" cy="25" r="6" fill="#FDE047"/><circle cx="13" cy="25" r="6" fill="#FACC15"/><circle cx="10" cy="16" r="6" fill="#FDE047"/><circle cx="18" cy="18" r="3.6" fill="#DC2626"/></svg>'
                        : '<svg class="fh-g-svg fh-g-tet-lantern" viewBox="0 0 38 48"><line x1="19" y1="0" x2="19" y2="6" stroke="#FDE047" stroke-width="1.8"/><rect x="13" y="6" width="12" height="3.5" rx="1.2" fill="#FBBF24"/><ellipse cx="19" cy="21" rx="13" ry="12" fill="#DC2626" stroke="#FDE047" stroke-width="1.5"/><ellipse cx="19" cy="21" rx="6" ry="12" fill="none" stroke="#FACC15" stroke-width="1.2"/><circle cx="19" cy="21" r="3.5" fill="#FEF08A" opacity="0.85"/><rect x="13" y="33" width="12" height="3.5" rx="1.2" fill="#FBBF24"/><line x1="16" y1="36.5" x2="15" y2="46" stroke="#F59E0B" stroke-width="1.6"/><line x1="19" y1="36.5" x2="19" y2="47" stroke="#FDE047" stroke-width="1.8"/><line x1="22" y1="36.5" x2="23" y2="46" stroke="#F59E0B" stroke-width="1.6"/></svg>';
                    items.push('<span class="fh-g-item" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + tSvg + '</span>');
                } else if (garlandType === 'xmas-lights') {
                    var xColors = ['#EF4444', '#FACC15', '#22C55E', '#38BDF8'];
                    var xc = xColors[i % xColors.length];
                    var xSvg = '<svg class="fh-g-svg fh-g-bulb" viewBox="0 0 28 38"><line x1="14" y1="0" x2="14" y2="8" stroke="#86EFAC" stroke-width="1.8"/><rect x="10" y="7" width="8" height="5" rx="1.5" fill="#E2E8F0"/><circle cx="14" cy="22" r="10" fill="' + xc + '" stroke="rgba(255,255,255,0.65)" stroke-width="1.2"/><circle cx="11" cy="18" r="3" fill="rgba(255,255,255,0.75)"/></svg>';
                    items.push('<span class="fh-g-item fh-g-twinkle" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + xSvg + '</span>');
                } else if (garlandType === 'hearts-lights') {
                    var hCol = i % 2 === 0 ? '#FB7185' : '#F472B6';
                    var vSvg = '<svg class="fh-g-svg fh-g-heart" viewBox="0 0 34 34"><path d="M17 29 C17 29 4 21 4 12 C4 7.5 7.5 4.5 11.5 4.5 C14.2 4.5 16.2 6 17 8 C17.8 6 19.8 4.5 22.5 4.5 C26.5 4.5 30 7.5 30 12 C30 21 17 29 17 29 Z" fill="' + hCol + '" stroke="#FFF1F2" stroke-width="1.3"/><circle cx="11.5" cy="10.5" r="2.2" fill="rgba(255,255,255,0.7)"/></svg>';
                    items.push('<span class="fh-g-item fh-g-twinkle" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + vSvg + '</span>');
                } else if (garlandType === 'vangogh-stars') {
                    var isMoon = (i % 4 === 1);
                    var vgSvg = isMoon
                        ? '<svg class="fh-g-svg fh-g-vg" viewBox="0 0 36 36"><circle cx="18" cy="18" r="14" fill="rgba(250,204,21,0.22)"/><path d="M21 7 A10 10 0 1 0 27 25 A8 8 0 1 1 21 7 Z" fill="#FACC15" stroke="#FEF08A" stroke-width="1.2"/></svg>'
                        : '<svg class="fh-g-svg fh-g-vg" viewBox="0 0 36 36"><circle cx="18" cy="18" r="13" fill="none" stroke="rgba(56,189,248,0.45)" stroke-width="1.8" stroke-dasharray="4 3"/><circle cx="18" cy="18" r="8" fill="rgba(250,204,21,0.35)"/><circle cx="18" cy="18" r="4.5" fill="#FEF08A"/></svg>';
                    items.push('<span class="fh-g-item fh-g-twinkle" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + vgSvg + '</span>');
                } else if (garlandType === 'floral-lights') {
                    var fCols = ['#F472B6', '#C084FC', '#FBBF24', '#FB7185'];
                    var fc = fCols[i % fCols.length];
                    var fSvg = '<svg class="fh-g-svg fh-g-blossom" viewBox="0 0 32 32"><circle cx="16" cy="8" r="5" fill="' + fc + '"/><circle cx="23" cy="14" r="5" fill="' + fc + '"/><circle cx="20" cy="22" r="5" fill="' + fc + '"/><circle cx="12" cy="22" r="5" fill="' + fc + '"/><circle cx="9" cy="14" r="5" fill="' + fc + '"/><circle cx="16" cy="16" r="3.2" fill="#FEF08A"/></svg>';
                    items.push('<span class="fh-g-item fh-g-twinkle" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + fSvg + '</span>');
                } else {
                    var sCol = i % 2 === 0 ? '#FACC15' : '#FEF08A';
                    var sSvg = '<svg class="fh-g-svg fh-g-star" viewBox="0 0 32 32"><polygon points="16,2 19.5,11.5 29.5,12 21.5,18 24.5,28 16,22 7.5,28 10.5,18 2.5,12 12.5,11.5" fill="' + sCol + '" stroke="#B45309" stroke-width="1"/></svg>';
                    items.push('<span class="fh-g-item fh-g-twinkle" style="margin-top:' + drop + ';animation-delay:' + delay + ';">' + sSvg + '</span>');
                }
            }
            return '<div class="fh-garland-cord"></div><div class="fh-garland-row">' + items.join('') + '</div>';
        }

        function renderHeaderGarland() {
            // Gỡ bỏ dây trang trí gắn dưới thanh header dính để tuyệt đối không bao giờ che chữ khi cuộn trang.
            // Dây đèn lồng / bí ngô / đèn nháy SVG được đặt gọn bên trong mép trên của khung tranh lễ hội (#fhFestivalShowcase).
            var old = document.getElementById('fhHeaderGarland');
            if (old) old.remove();
        }

        function renderFestivalShowcase(theme, opts, darkMode) {
            var old = document.getElementById('fhFestivalShowcase');
            if (old) old.remove();
            if (!theme || theme === 'default' || theme === 'custom') return;
            var meta = THEME_META[theme];
            if (!meta || !meta.art) return;

            var path = window.location.pathname || '';
            if (path.indexOf('/auth/') === 0 || path.indexOf('/orders/checkout') === 0 || path.indexOf('/admin/') === 0) return;

            var main = document.querySelector('main.main-content');
            if (!main) return;
            var container = main.querySelector('.container') || main;

            var collapsed = false;
            try { collapsed = sessionStorage.getItem(SHOWCASE_COLLAPSE_KEY) === theme; } catch (e) {}

            // Chỉ dùng câu băng rôn Admin đặt khi chủ đề đang xem trùng với chủ đề cửa hàng (tránh lỗi hiện chữ Tết trên chủ đề Van Gogh!)
            var globalCfg = getGlobalConfig();
            var isMatchingGlobalTheme = (theme === globalCfg.theme);
            var globalBanner = (isMatchingGlobalTheme && opts && opts.banner && opts.banner.trim()) ? opts.banner.trim() : '';
            var displayHeadline = globalBanner || meta.headline;
            var artUrl = (!darkMode && meta.artLight) ? meta.artLight : meta.art;
            var garlandBlock = (meta.garland && meta.garland !== 'none')
                ? '<div class="fh-showcase-garland" aria-hidden="true">' + buildGarlandHtml(meta.garland) + '</div>'
                : '';

            var box = document.createElement('section');
            box.id = 'fhFestivalShowcase';
            box.className = 'fh-festival-showcase' + (collapsed ? ' is-collapsed' : '');
            box.setAttribute('data-fh-theme-art', theme);
            box.innerHTML =
                '<div class="fh-fs-bg" style="background-image:url(\'' + artUrl + '\');"></div>' +
                '<div class="fh-fs-scrim"></div>' +
                '<div class="fh-fs-shimmer"></div>' +
                garlandBlock +
                '<div class="fh-fs-content">' +
                '  <div class="fh-fs-badge">' + meta.badge + '</div>' +
                '  <h2 class="fh-fs-title">' + displayHeadline.replace(/</g, '&lt;') + '</h2>' +
                '  <p class="fh-fs-sub">' + meta.sub + '</p>' +
                '  <div class="fh-fs-actions">' +
                '    <a href="/products#productCatalog" class="fh-fs-cta">✨ Khám phá ưu đãi lễ hội &rarr;</a>' +
                '    <button type="button" class="fh-fs-toggle" id="fhFsToggleBtn">' + (collapsed ? '👁 Mở ảnh lễ hội' : '▴ Thu gọn') + '</button>' +
                '  </div>' +
                '</div>';

            if (container.firstChild) {
                container.insertBefore(box, container.firstChild);
            } else {
                container.appendChild(box);
            }

            var tbtn = box.querySelector('#fhFsToggleBtn');
            if (tbtn) {
                tbtn.addEventListener('click', function () {
                    var nowCollapsed = box.classList.toggle('is-collapsed');
                    tbtn.textContent = nowCollapsed ? '👁 Mở ảnh lễ hội' : '▴ Thu gọn';
                    try {
                        if (nowCollapsed) sessionStorage.setItem(SHOWCASE_COLLAPSE_KEY, theme);
                        else sessionStorage.removeItem(SHOWCASE_COLLAPSE_KEY);
                    } catch (e) {}
                    if (typeof window.fhRetranslatePage === 'function') window.fhRetranslatePage();
                });
            }
            if (typeof window.fhRetranslatePage === 'function') {
                setTimeout(function () { window.fhRetranslatePage(); }, 30);
            }
        }

        function startAmbientCanvas(mode) {
            stopAmbientCanvas();
            if (!mode || mode === 'none' || !document.body) return;
            if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;

            var canvas = document.createElement('canvas');
            canvas.id = 'fhAmbientCanvas';
            canvas.className = 'fh-ambient-canvas';
            canvas.setAttribute('aria-hidden', 'true');
            document.body.appendChild(canvas);

            var ctx = canvas.getContext('2d');
            if (!ctx) return;

            var W = 0, H = 0, dpr = Math.min(window.devicePixelRatio || 1, 2);
            function resize() {
                W = window.innerWidth;
                H = window.innerHeight;
                canvas.width = Math.floor(W * dpr);
                canvas.height = Math.floor(H * dpr);
                canvas.style.width = W + 'px';
                canvas.style.height = H + 'px';
                ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
            }
            resize();
            activeCanvasResize = resize;
            window.addEventListener('resize', resize);

            var isFireworks = (mode === 'fireworks-tet' || mode === 'fireworks-gold' || mode === 'bf-sparks');
            var rockets = [];
            var sparks = [];
            var items = [];

            var fwPalettes = {
                'fireworks-tet':  ['#FACC15', '#EF4444', '#FB7185', '#FDE047', '#F97316', '#FFFFFF'],
                'fireworks-gold': ['#FACC15', '#EF4444', '#F59E0B', '#FEF08A', '#38BDF8', '#FFFFFF'],
                'bf-sparks':      ['#FACC15', '#EF4444', '#F97316', '#E879F9', '#FFFFFF']
            };

            // Đặt các hạt hiệu ứng gọn ở hai viền trái/phải màn hình (sau lớp nội dung chính) để không bao giờ che sản phẩm hay chữ
            function pickWingX() {
                if (W >= 1320) {
                    var wing = Math.max(70, Math.min(260, (W - 1220) / 2 + 12));
                    return Math.random() < 0.5
                        ? Math.random() * wing
                        : (W - wing) + Math.random() * wing;
                }
                return Math.random() < 0.5
                    ? Math.random() * (W * 0.14)
                    : W * 0.86 + Math.random() * (W * 0.14);
            }

            function spawnRocket() {
                var side = Math.random() < 0.5 ? (0.03 + Math.random() * 0.11) : (0.86 + Math.random() * 0.11);
                rockets.push({
                    x: W * side,
                    y: H + 12,
                    vx: (Math.random() - 0.5) * 0.9,
                    vy: -(7.2 + Math.random() * 3.4),
                    targetY: H * (0.14 + Math.random() * 0.28),
                    color: (fwPalettes[mode] || fwPalettes['fireworks-gold'])[Math.floor(Math.random() * 5)]
                });
            }

            function explode(x, y) {
                var pal = fwPalettes[mode] || fwPalettes['fireworks-gold'];
                var count = 28 + Math.floor(Math.random() * 14);
                var baseCol = pal[Math.floor(Math.random() * pal.length)];
                for (var i = 0; i < count; i++) {
                    var angle = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.2;
                    var speed = 1.6 + Math.random() * 3.6;
                    sparks.push({
                        x: x, y: y,
                        vx: Math.cos(angle) * speed,
                        vy: Math.sin(angle) * speed,
                        alpha: 1,
                        decay: 0.014 + Math.random() * 0.012,
                        size: 1.8 + Math.random() * 2.2,
                        color: Math.random() < 0.55 ? baseCol : pal[Math.floor(Math.random() * pal.length)]
                    });
                }
            }

            // Khởi tạo các hạt nổi / rơi gọn gàng ở hai bên viền lễ hội (đằng sau nội dung chính)
            var count = mode === 'snowfall' ? 38 : (mode === 'vangogh-swirl' ? 24 : (isFireworks ? 16 : 22));
            for (var i = 0; i < count; i++) {
                items.push({
                    x: pickWingX(),
                    y: Math.random() * H,
                    r: 4 + Math.random() * 8,
                    vx: (Math.random() - 0.5) * 0.65,
                    vy: 0.45 + Math.random() * 1.05,
                    phase: Math.random() * Math.PI * 2,
                    rot: Math.random() * Math.PI * 2,
                    rotSpd: (Math.random() - 0.5) * 0.025,
                    hue: i % 5
                });
            }

            function drawSnowflake(x, y, r, rot) {
                var darkNow = isDarkActive();
                ctx.save();
                ctx.translate(x, y);
                ctx.rotate(rot);
                ctx.strokeStyle = darkNow ? 'rgba(255,255,255,0.92)' : 'rgba(14,116,144,0.78)';
                ctx.lineWidth = darkNow ? 1.4 : 1.7;
                ctx.shadowColor = darkNow ? '#BAE6FD' : '#FFFFFF';
                ctx.shadowBlur = darkNow ? 8 : 6;
                for (var a = 0; a < 6; a++) {
                    ctx.rotate(Math.PI / 3);
                    ctx.beginPath();
                    ctx.moveTo(0, 0);
                    ctx.lineTo(0, -r);
                    ctx.moveTo(0, -r * 0.55);
                    ctx.lineTo(r * 0.28, -r * 0.78);
                    ctx.moveTo(0, -r * 0.55);
                    ctx.lineTo(-r * 0.28, -r * 0.78);
                    ctx.stroke();
                }
                ctx.restore();
            }

            function drawHeart(x, y, s, col) {
                ctx.save();
                ctx.translate(x, y);
                ctx.scale(s / 14, s / 14);
                ctx.beginPath();
                ctx.moveTo(0, 5);
                ctx.bezierCurveTo(-12, -5, -14, -15, 0, -7);
                ctx.bezierCurveTo(14, -15, 12, -5, 0, 5);
                ctx.fillStyle = col;
                ctx.shadowColor = '#F472B6';
                ctx.shadowBlur = 10;
                ctx.fill();
                ctx.restore();
            }

            function drawSkyLantern(x, y, s, phase) {
                var glow = 0.72 + Math.sin(phase) * 0.2;
                ctx.save();
                ctx.translate(x, y);
                var grad = ctx.createRadialGradient(0, 0, 1, 0, 0, s * 2.2);
                grad.addColorStop(0, 'rgba(254,240,138,' + (0.65 * glow) + ')');
                grad.addColorStop(0.5, 'rgba(249,115,22,' + (0.28 * glow) + ')');
                grad.addColorStop(1, 'rgba(249,115,22,0)');
                ctx.fillStyle = grad;
                ctx.beginPath();
                ctx.arc(0, 0, s * 2.2, 0, Math.PI * 2);
                ctx.fill();

                ctx.fillStyle = 'rgba(234,88,12,0.88)';
                ctx.beginPath();
                ctx.moveTo(-s * 0.65, -s * 0.85);
                ctx.quadraticCurveTo(0, -s * 1.18, s * 0.65, -s * 0.85);
                ctx.lineTo(s * 0.45, s * 0.75);
                ctx.lineTo(-s * 0.45, s * 0.75);
                ctx.closePath();
                ctx.fill();

                ctx.fillStyle = '#FEF08A';
                ctx.beginPath();
                ctx.arc(0, s * 0.45, s * 0.25, 0, Math.PI * 2);
                ctx.fill();
                ctx.restore();
            }

            function drawPetal(x, y, s, rot, col) {
                ctx.save();
                ctx.translate(x, y);
                ctx.rotate(rot);
                ctx.fillStyle = col;
                ctx.shadowColor = col;
                ctx.shadowBlur = 6;
                ctx.beginPath();
                ctx.ellipse(0, 0, s * 0.75, s * 0.4, 0, 0, Math.PI * 2);
                ctx.fill();
                ctx.restore();
            }

            function drawStarHalo(x, y, s, phase) {
                var pulse = 0.65 + Math.sin(phase) * 0.35;
                ctx.save();
                ctx.translate(x, y);
                var g = ctx.createRadialGradient(0, 0, 1, 0, 0, s * 2.4 * pulse);
                g.addColorStop(0, 'rgba(254,240,138,0.92)');
                g.addColorStop(0.45, 'rgba(250,204,21,0.34)');
                g.addColorStop(0.75, 'rgba(56,189,248,0.16)');
                g.addColorStop(1, 'rgba(56,189,248,0)');
                ctx.fillStyle = g;
                ctx.beginPath();
                ctx.arc(0, 0, s * 2.4 * pulse, 0, Math.PI * 2);
                ctx.fill();
                ctx.fillStyle = '#FEF9C3';
                ctx.beginPath();
                ctx.arc(0, 0, Math.max(1.5, s * 0.34), 0, Math.PI * 2);
                ctx.fill();
                ctx.restore();
            }

            var frame = 0;
            function tick() {
                activeCanvasRaf = requestAnimationFrame(tick);
                if (document.hidden) return;
                frame++;
                ctx.clearRect(0, 0, W, H);

                if (isFireworks) {
                    if (frame % 75 === 10 && rockets.length < 3) spawnRocket();
                    for (var ri = rockets.length - 1; ri >= 0; ri--) {
                        var rk = rockets[ri];
                        rk.x += rk.vx;
                        rk.y += rk.vy;
                        rk.vy += 0.08;
                        ctx.fillStyle = rk.color;
                        ctx.shadowColor = rk.color;
                        ctx.shadowBlur = 10;
                        ctx.beginPath();
                        ctx.arc(rk.x, rk.y, 2.6, 0, Math.PI * 2);
                        ctx.fill();
                        if (rk.y <= rk.targetY || rk.vy >= 0) {
                            explode(rk.x, rk.y);
                            rockets.splice(ri, 1);
                        }
                    }
                    for (var si = sparks.length - 1; si >= 0; si--) {
                        var sp = sparks[si];
                        sp.x += sp.vx;
                        sp.y += sp.vy;
                        sp.vx *= 0.985;
                        sp.vy = sp.vy * 0.985 + 0.045;
                        sp.alpha -= sp.decay;
                        if (sp.alpha <= 0) {
                            sparks.splice(si, 1);
                            continue;
                        }
                        ctx.globalAlpha = Math.max(0, sp.alpha);
                        ctx.fillStyle = sp.color;
                        ctx.shadowColor = sp.color;
                        ctx.shadowBlur = 8;
                        ctx.beginPath();
                        ctx.arc(sp.x, sp.y, sp.size, 0, Math.PI * 2);
                        ctx.fill();
                    }
                    ctx.globalAlpha = 1;
                    ctx.shadowBlur = 0;

                    if (mode === 'fireworks-tet') {
                        var tetCols = ['rgba(250,204,21,0.82)', 'rgba(244,114,182,0.78)', 'rgba(254,240,138,0.82)'];
                        for (var ti = 0; ti < items.length; ti++) {
                            var tp = items[ti];
                            tp.phase += 0.03;
                            tp.y += tp.vy * 0.75;
                            tp.x += Math.sin(tp.phase) * 0.6;
                            tp.rot += tp.rotSpd;
                            if (tp.y > H + 15) { tp.y = -15; tp.x = pickWingX(); }
                            drawPetal(tp.x, tp.y, tp.r * 0.9, tp.rot, tetCols[tp.hue % 3]);
                        }
                    }
                } else if (mode === 'sky-lanterns') {
                    for (var li = 0; li < items.length; li++) {
                        var ln = items[li];
                        ln.phase += 0.04;
                        ln.y -= ln.vy * 0.65;
                        ln.x += Math.sin(ln.phase * 0.6) * 0.45;
                        if (ln.y < -30) { ln.y = H + 25; ln.x = pickWingX(); }
                        if (li % 3 === 0) {
                            drawSkyLantern(ln.x, ln.y, ln.r + 3, ln.phase);
                        } else {
                            drawStarHalo(ln.x, ln.y, ln.r * 0.45, ln.phase);
                        }
                    }
                } else if (mode === 'halloween-magic') {
                    var hCols = ['#F97316', '#A855F7', '#FACC15', '#FB923C'];
                    for (var hi = 0; hi < items.length; hi++) {
                        var hm = items[hi];
                        hm.phase += 0.035;
                        if (hi % 3 === 0) {
                            // Lá phong thu rơi
                            hm.y += hm.vy * 0.85;
                            hm.x += Math.sin(hm.phase) * 0.85;
                            hm.rot += hm.rotSpd;
                            if (hm.y > H + 16) { hm.y = -16; hm.x = pickWingX(); }
                            drawPetal(hm.x, hm.y, hm.r * 1.1, hm.rot, hi % 6 === 0 ? 'rgba(234,88,12,0.82)' : 'rgba(245,158,11,0.78)');
                        } else {
                            // Đom đóm phép thuật cam/tím
                            hm.y -= hm.vy * 0.35;
                            hm.x += Math.cos(hm.phase * 0.8) * 0.65;
                            if (hm.y < -20) { hm.y = H + 20; hm.x = pickWingX(); }
                            var orbCol = hCols[hm.hue % hCols.length];
                            ctx.globalAlpha = 0.45 + Math.sin(hm.phase) * 0.35;
                            ctx.fillStyle = orbCol;
                            ctx.shadowColor = orbCol;
                            ctx.shadowBlur = 14;
                            ctx.beginPath();
                            ctx.arc(hm.x, hm.y, Math.max(2.2, hm.r * 0.38), 0, Math.PI * 2);
                            ctx.fill();
                            ctx.globalAlpha = 1;
                            ctx.shadowBlur = 0;
                        }
                    }
                } else if (mode === 'snowfall') {
                    for (var ni = 0; ni < items.length; ni++) {
                        var sn = items[ni];
                        sn.phase += 0.025;
                        sn.y += sn.vy * 0.85;
                        sn.x += Math.sin(sn.phase) * 0.55;
                        sn.rot += sn.rotSpd * 0.6;
                        if (sn.y > H + 16) { sn.y = -16; sn.x = pickWingX(); }
                        if (ni % 3 === 0) {
                            drawSnowflake(sn.x, sn.y, sn.r * 0.85, sn.rot);
                        } else {
                            ctx.fillStyle = 'rgba(255,255,255,0.75)';
                            ctx.shadowColor = '#E0F2FE';
                            ctx.shadowBlur = 6;
                            ctx.beginPath();
                            ctx.arc(sn.x, sn.y, Math.max(1.8, sn.r * 0.34), 0, Math.PI * 2);
                            ctx.fill();
                            ctx.shadowBlur = 0;
                        }
                    }
                } else if (mode === 'floating-hearts') {
                    var vCols = ['rgba(244,63,94,0.65)', 'rgba(244,114,182,0.72)', 'rgba(251,113,133,0.68)', 'rgba(253,164,175,0.75)'];
                    for (var vi = 0; vi < items.length; vi++) {
                        var ht = items[vi];
                        ht.phase += 0.035;
                        ht.y -= ht.vy * 0.72;
                        ht.x += Math.sin(ht.phase) * 0.55;
                        if (ht.y < -20) { ht.y = H + 20; ht.x = pickWingX(); }
                        drawHeart(ht.x, ht.y, ht.r + 3, vCols[ht.hue % vCols.length]);
                    }
                } else if (mode === 'petals-pink' || mode === 'petals-gold') {
                    var pCols = mode === 'petals-gold'
                        ? ['rgba(250,204,21,0.82)', 'rgba(251,146,60,0.75)', 'rgba(244,114,182,0.70)', 'rgba(52,211,153,0.65)']
                        : ['rgba(244,114,182,0.78)', 'rgba(192,132,252,0.74)', 'rgba(251,207,232,0.85)', 'rgba(253,224,71,0.72)'];
                    for (var pi = 0; pi < items.length; pi++) {
                        var pt = items[pi];
                        pt.phase += 0.03;
                        pt.y += pt.vy * 0.75;
                        pt.x += Math.sin(pt.phase) * 0.75;
                        pt.rot += pt.rotSpd;
                        if (pt.y > H + 16) { pt.y = -16; pt.x = pickWingX(); }
                        drawPetal(pt.x, pt.y, pt.r * 0.95, pt.rot, pCols[pt.hue % pCols.length]);
                    }
                } else if (mode === 'vangogh-swirl') {
                    for (var gi = 0; gi < items.length; gi++) {
                        var vg = items[gi];
                        vg.phase += 0.03;
                        vg.x += Math.cos(vg.phase * 0.5) * 0.35;
                        vg.y += Math.sin(vg.phase * 0.5) * 0.25;
                        drawStarHalo(vg.x, vg.y, vg.r * 0.85, vg.phase);
                    }
                }
            }
            if (isFireworks) spawnRocket();
            tick();
        }

        function renderAmbientEffect(theme, customEffect, opts, darkMode) {
            var old = document.getElementById('fhAmbientLayer');
            if (old) old.remove();
            renderHeaderGarland(theme);
            renderFestivalShowcase(theme, opts, darkMode);
            startAmbientCanvas(resolveCanvasMode(theme, customEffect));
        }

        function syncPickerControls(theme, mode, isDirty) {
            var meta = THEME_META[theme] || THEME_META.default;
            var dark = mode === 'dark';
            var modeIco = dark ? '🌙' : '☀️';
            document.querySelectorAll('[data-fh-theme-toggle]').forEach(function (btn) {
                var ico = btn.querySelector('.fh-theme-ico');
                var lbl = btn.querySelector('.fh-theme-lbl');
                if (ico) ico.textContent = theme === 'default' ? modeIco : meta.ico;
                if (lbl) lbl.textContent = theme === 'default' ? (dark ? 'Tối' : 'Sáng') : meta.label;
                btn.setAttribute('aria-pressed', dark ? 'true' : 'false');
                btn.title = 'Chủ đề: ' + meta.full + ' (' + (dark ? 'Tối' : 'Sáng') + ') — Bấm để tùy chỉnh & lưu';
            });
            document.querySelectorAll('[data-fh-theme-opt]').forEach(function (opt) {
                opt.classList.toggle('active', opt.getAttribute('data-fh-theme-opt') === theme);
            });
            document.querySelectorAll('[data-fh-mode-opt]').forEach(function (opt) {
                opt.classList.toggle('active', opt.getAttribute('data-fh-mode-opt') === mode);
            });
            document.querySelectorAll('[data-fh-draft-note]').forEach(function (n) {
                n.style.display = isDirty ? 'block' : 'none';
            });
            if (typeof window.fhRetranslatePage === 'function') {
                setTimeout(function () { window.fhRetranslatePage(); }, 20);
            }
        }

        function syncChartsTheme(dark) {
            if (typeof window.Chart === 'undefined') return;
            try {
                var tickColor = dark ? '#E2E8F0' : '#4B5563';
                var gridColor = dark ? 'rgba(148, 163, 184, 0.16)' : '#F3F4F6';
                var legendColor = dark ? '#F8FAFC' : '#374151';
                if (window.Chart.defaults) {
                    window.Chart.defaults.color = tickColor;
                    window.Chart.defaults.borderColor = gridColor;
                }
                var instMap = window.Chart.instances || {};
                Object.keys(instMap).forEach(function (k) {
                    var ch = instMap[k];
                    if (!ch || !ch.options) return;
                    if (ch.options.scales) {
                        Object.keys(ch.options.scales).forEach(function (sk) {
                            var sc = ch.options.scales[sk];
                            if (sc && sc.ticks) sc.ticks.color = tickColor;
                            if (sc && sc.grid && sc.grid.display !== false) sc.grid.color = gridColor;
                        });
                    }
                    if (ch.options.plugins && ch.options.plugins.legend && ch.options.plugins.legend.labels) {
                        ch.options.plugins.legend.labels.color = legendColor;
                    }
                    if (typeof ch.update === 'function') ch.update('none');
                });
            } catch (e) {}
        }

        function ensureObserver() {
            if (contrastObserver || typeof MutationObserver === 'undefined' || !document.body) return;
            contrastObserver = new MutationObserver(function (mutations) {
                if (!isDarkActive() || isAuditing) return;
                var hasNewNodes = false;
                for (var i = 0; i < mutations.length; i++) {
                    if (mutations[i].type === 'childList' && mutations[i].addedNodes && mutations[i].addedNodes.length > 0) {
                        hasNewNodes = true;
                        break;
                    }
                }
                if (!hasNewNodes) return;
                clearTimeout(contrastTimer);
                contrastTimer = setTimeout(function () {
                    window.fhAuditDarkContrast(document.body);
                }, 110);
            });
            contrastObserver.observe(document.body, { childList: true, subtree: true });
        }

        function applyVisual(theme, mode, customOpts) {
            var normTheme = normalizeTheme(theme);
            var normMode = normalizeMode(mode);
            var dark = normMode === 'dark';
            var opts = customOpts || getGlobalConfig();

            window.fhRestoreLightContrast();

            if (normTheme === 'default') {
                document.documentElement.removeAttribute('data-theme');
            } else {
                document.documentElement.setAttribute('data-theme', normTheme);
            }
            if (dark) {
                document.documentElement.setAttribute('data-theme-mode', 'dark');
            } else {
                document.documentElement.removeAttribute('data-theme-mode');
            }

            if (normTheme === 'custom') {
                document.documentElement.style.setProperty('--fh-custom-primary', opts.customPrimary || '#D70018');
                document.documentElement.style.setProperty('--fh-custom-accent', opts.customAccent || '#F59E0B');
            } else {
                document.documentElement.style.removeProperty('--fh-custom-primary');
                document.documentElement.style.removeProperty('--fh-custom-accent');
            }

            syncPickerControls(normTheme, normMode, !!(draftState && draftState.dirty));
            syncChartsTheme(dark);
            var hBanner = document.getElementById('fhHolidayBanner');
            if (hBanner) {
                var gCfg = getGlobalConfig();
                var activeBanner = (opts && typeof opts.banner === 'string' && opts.banner.trim()) ? opts.banner.trim() : (gCfg.banner || '').trim();
                var hBannerTxt = document.getElementById('fhHolidayBannerText');
                var showGlobalRibbon = !!(activeBanner && normTheme === gCfg.theme);
                if (showGlobalRibbon && hBannerTxt) {
                    hBannerTxt.textContent = activeBanner;
                }
                hBanner.style.display = showGlobalRibbon ? 'block' : 'none';
            }
            renderAmbientEffect(normTheme, opts.customEffect, opts, dark);
            if (typeof window.fhRetranslatePage === 'function') {
                window.fhRetranslatePage();
            }

            if (dark) {
                ensureObserver();
                window.fhAuditDarkContrast(document.body);
                if (typeof requestAnimationFrame === 'function') {
                    requestAnimationFrame(function () {
                        window.fhAuditDarkContrast(document.body);
                    });
                }
            }
        }

        window.fhApplyThemeVisual = applyVisual;

        window.fhGetTheme = function () {
            return getEffectiveSaved().theme;
        };

        window.fhPreviewTheme = function (theme) {
            var base = draftState || getEffectiveSaved();
            draftState = { theme: normalizeTheme(theme), mode: normalizeMode(base.mode), dirty: true };
            applyVisual(draftState.theme, draftState.mode);
        };

        window.fhPreviewMode = function (mode) {
            var base = draftState || getEffectiveSaved();
            draftState = { theme: normalizeTheme(base.theme), mode: normalizeMode(mode), dirty: true };
            applyVisual(draftState.theme, draftState.mode);
        };

        window.fhSaveUserTheme = function () {
            var state = draftState || getEffectiveSaved();
            var payload = {
                theme: normalizeTheme(state.theme),
                mode: normalizeMode(state.mode),
                savedAt: Date.now()
            };
            try {
                localStorage.setItem(OVERRIDE_KEY, JSON.stringify(payload));
                localStorage.removeItem(LEGACY_KEY);
            } catch (e) {}
            draftState = null;
            applyVisual(payload.theme, payload.mode);
            document.querySelectorAll('.fh-picker-menu.open').forEach(function (m) { m.classList.remove('open'); });
            if (typeof window.fhToast === 'function') {
                var meta = THEME_META[payload.theme] || THEME_META.default;
                window.fhToast(
                    'Đã lưu giao diện cá nhân: ' + meta.full + ' (' + (payload.mode === 'dark' ? 'Chế độ Tối' : 'Chế độ Sáng') + ').',
                    'success',
                    { title: '💾 Đã lưu giao diện', duration: 2800 }
                );
            }
        };

        window.fhResetToStoreTheme = function () {
            try {
                localStorage.removeItem(OVERRIDE_KEY);
                localStorage.removeItem(LEGACY_KEY);
            } catch (e) {}
            draftState = null;
            var g = getGlobalConfig();
            applyVisual(g.theme, g.mode, g);
            document.querySelectorAll('.fh-picker-menu.open').forEach(function (m) { m.classList.remove('open'); });
            if (typeof window.fhToast === 'function') {
                var meta = THEME_META[g.theme] || THEME_META.default;
                window.fhToast(
                    'Đang dùng giao diện chung của cửa hàng: ' + meta.full + ' (' + (g.mode === 'dark' ? 'Tối' : 'Sáng') + ').',
                    'info',
                    { title: '↺ Đã đồng bộ theo cửa hàng', duration: 2600 }
                );
            }
        };

        // Tương thích ngược nếu script cũ gọi fhSetTheme / fhToggleTheme
        window.fhSetTheme = function (theme) {
            if (theme === 'light' || theme === 'dark') {
                window.fhPreviewMode(theme);
            } else {
                window.fhPreviewTheme(theme);
            }
            window.fhSaveUserTheme();
        };
        window.fhToggleTheme = function () {
            window.fhPreviewMode(isDarkActive() ? 'light' : 'dark');
            window.fhSaveUserTheme();
        };

        function closeMenusAndRevertDraft() {
            var hadOpen = false;
            document.querySelectorAll('.fh-picker-menu.open').forEach(function (m) {
                m.classList.remove('open');
                hadOpen = true;
            });
            if (hadOpen && draftState && draftState.dirty) {
                draftState = null;
                var eff = getEffectiveSaved();
                applyVisual(eff.theme, eff.mode, eff);
            }
        }

        window.fhTogglePickerMenu = function (menuId, ev) {
            if (ev) {
                ev.preventDefault();
                ev.stopPropagation();
            }
            var target = document.getElementById(menuId);
            if (!target) return;
            var willOpen = !target.classList.contains('open');
            closeMenusAndRevertDraft();
            if (willOpen) {
                var eff = getEffectiveSaved();
                draftState = { theme: eff.theme, mode: eff.mode, dirty: false };
                syncPickerControls(eff.theme, eff.mode, false);
                target.classList.add('open');
            }
        };

        document.addEventListener('click', function (ev) {
            if (ev.target && ev.target.closest && ev.target.closest('.fh-picker-wrap')) return;
            closeMenusAndRevertDraft();
        });
        document.addEventListener('keydown', function (ev) {
            if (ev.key === 'Escape') closeMenusAndRevertDraft();
        });

        // Đồng bộ giao diện cá nhân giữa các tab đang mở
        window.addEventListener('storage', function (ev) {
            if (ev && (ev.key === OVERRIDE_KEY || ev.key === LEGACY_KEY)) {
                draftState = null;
                var eff = getEffectiveSaved();
                applyVisual(eff.theme, eff.mode, eff);
            }
        });

        // Tự động lắng nghe Admin đổi giao diện toàn hệ thống (không cần F5!)
        function syncGlobalThemeFromServer() {
            if (window.location.pathname === '/admin/themes') return;
            fetch('/api/theme/global', { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (data) {
                    if (!data || !data.version) return;
                    if (lastGlobalVersion !== null && String(data.version) !== String(lastGlobalVersion)) {
                        window.__FH_GLOBAL_THEME__ = data;
                        // Cập nhật băng rôn ngày lễ trên cửa hàng
                        var bannerEl = document.getElementById('fhHolidayBanner');
                        var bannerTextEl = document.getElementById('fhHolidayBannerText');
                        if (bannerEl) {
                            if (data.banner && data.banner.trim()) {
                                if (bannerTextEl) bannerTextEl.textContent = data.banner;
                                else bannerEl.textContent = data.banner;
                                bannerEl.style.display = 'block';
                            } else {
                                bannerEl.style.display = 'none';
                            }
                        }
                        // Nếu khách hàng CHƯA lưu giao diện cá nhân -> tự động đổi theo Admin ngay!
                        if (!readUserOverride() && !(draftState && draftState.dirty)) {
                            applyVisual(data.theme, data.mode, data);
                            if (typeof window.fhToast === 'function') {
                                var meta = THEME_META[normalizeTheme(data.theme)] || THEME_META.default;
                                window.fhToast(
                                    'Cửa hàng vừa cập nhật giao diện chủ đề ' + meta.full + '!',
                                    'info',
                                    { title: meta.ico + ' Giao diện mới', duration: 3200 }
                                );
                            }
                        }
                    }
                    lastGlobalVersion = data.version;
                })
                .catch(function () {});
        }

        function bootTheme() {
            var g = getGlobalConfig();
            lastGlobalVersion = g.version;
            var eff = getEffectiveSaved();
            applyVisual(eff.theme, eff.mode, eff);
            setTimeout(function () {
                if (isDarkActive()) {
                    syncChartsTheme(true);
                    window.fhAuditDarkContrast(document.body);
                }
            }, 350);
            setInterval(syncGlobalThemeFromServer, 6000);
        }

        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', bootTheme);
        } else {
            bootTheme();
        }
    })();

    // ======================================================================
    // 0B. REUSABLE LIVE PRODUCT SEARCH AUTOCOMPLETE (tìm theo #ID hoặc từ khóa)
    //     Tự động portal ra document.body (position: fixed) để không bao giờ bị
    //     cắt xén hay sinh thanh cuộn xấu bên trong các khung .panel/.card có overflow!
    // ======================================================================
    window.fhAttachProductSearch = function (opts) {
        if (!opts || !opts.inputId || !opts.dropdownId) return null;
        var input = document.getElementById(opts.inputId);
        var dropdown = document.getElementById(opts.dropdownId);
        var hidden = opts.hiddenId ? document.getElementById(opts.hiddenId) : null;
        var clearBtn = opts.clearBtnId ? document.getElementById(opts.clearBtnId) : null;
        if (!input || !dropdown) return null;
        if (input.getAttribute('data-fh-ps-bound') === '1') return null;
        input.setAttribute('data-fh-ps-bound', '1');

        // Di chuyển dropdown ra ngoài document.body để không bị clipping bởi ancestor overflow:auto/hidden
        if (dropdown.parentElement !== document.body) {
            document.body.appendChild(dropdown);
        }
        function isPsDark() {
            return document.documentElement.getAttribute('data-theme-mode') === 'dark'
                || document.documentElement.getAttribute('data-theme') === 'dark';
        }
        function applyDropShellTheme() {
            var dk = isPsDark();
            dropdown.style.background = dk ? '#141D2F' : '#FFFFFF';
            dropdown.style.border = dk ? '1.5px solid #3B4E6B' : '1.5px solid #CBD5E1';
            dropdown.style.boxShadow = dk
                ? '0 22px 48px rgba(0, 0, 0, 0.65), 0 4px 14px rgba(0, 0, 0, 0.35)'
                : '0 20px 44px rgba(15, 23, 42, 0.20), 0 4px 12px rgba(15, 23, 42, 0.08)';
        }
        dropdown.style.position = 'fixed';
        dropdown.style.zIndex = '9999';
        dropdown.style.borderRadius = '12px';
        dropdown.style.overflow = 'hidden';
        dropdown.style.display = 'none';
        dropdown.style.boxSizing = 'border-box';
        applyDropShellTheme();

        var debounceTimer = null;
        var activeIdx = -1;
        var lastItems = [];
        var lastQuery = '';
        var reqSeq = 0;

        function esc(s) {
            return String(s == null ? '' : s)
                .replace(/&/g, '&amp;').replace(/</g, '&lt;')
                .replace(/>/g, '&gt;').replace(/"/g, '&quot;');
        }
        function fmtPrice(v) {
            return Math.round(Number(v || 0)).toLocaleString('vi-VN') + ' ₫';
        }
        function highlightText(text, query) {
            var safe = esc(text);
            var q = String(query || '').trim().replace(/^#/, '');
            if (!q || q.length < 2) return safe;
            try {
                var re = new RegExp('(' + q.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ')', 'ig');
                var markStyle = isPsDark()
                    ? 'background:rgba(239,68,68,0.34);color:#FECACA;padding:0 2px;border-radius:3px;font-weight:800;'
                    : 'background:#FEE2E2;color:#B91C1C;padding:0 2px;border-radius:3px;font-weight:800;';
                return safe.replace(re, '<mark style="' + markStyle + '">$1</mark>');
            } catch (e) {
                return safe;
            }
        }
        function positionDrop() {
            if (dropdown.style.display === 'none') return;
            var rect = input.getBoundingClientRect();
            if (rect.width === 0 && rect.height === 0) {
                hideDrop();
                return;
            }
            var vw = window.innerWidth || document.documentElement.clientWidth || 1200;
            var vh = window.innerHeight || document.documentElement.clientHeight || 800;
            var desiredMinW = Number(opts.minWidth || 540);
            var dropW = Math.min(Math.max(rect.width, desiredMinW), vw - 28);
            var left = rect.left;
            if (left + dropW > vw - 14) {
                left = Math.max(14, vw - dropW - 14);
            }
            var spaceBelow = vh - rect.bottom - 14;
            var spaceAbove = rect.top - 14;
            var maxH = Math.min(400, Math.max(220, spaceBelow));
            var top = rect.bottom + 6;
            if (spaceBelow < 210 && spaceAbove > spaceBelow) {
                maxH = Math.min(380, Math.max(180, spaceAbove - 6));
                top = Math.max(12, rect.top - maxH - 6);
            }
            dropdown.style.left = Math.round(left) + 'px';
            dropdown.style.top = Math.round(top) + 'px';
            dropdown.style.width = Math.round(dropW) + 'px';
            dropdown.style.right = 'auto';
            dropdown.style.maxHeight = Math.round(maxH) + 'px';
            var listEl = dropdown.querySelector('.fh-ps-scroll');
            if (listEl) {
                listEl.style.maxHeight = Math.max(140, Math.round(maxH - 42)) + 'px';
            }
        }
        function toggleClear() {
            if (!clearBtn) return;
            var hasVal = (input.value && input.value.trim() !== '') || (hidden && hidden.value);
            clearBtn.style.display = hasVal ? 'inline-flex' : 'none';
        }
        function hideDrop() {
            dropdown.style.display = 'none';
            activeIdx = -1;
        }
        function highlightActive(scrollIntoView) {
            var dk = isPsDark();
            var rows = dropdown.querySelectorAll('.fh-ps-row');
            rows.forEach(function (r, idx) {
                var active = idx === activeIdx;
                r.style.background = active ? (dk ? '#1E2C45' : '#FFF5F5') : (dk ? '#141D2F' : '#FFFFFF');
                r.style.borderLeftColor = active ? '#EF4444' : 'transparent';
                var badge = r.querySelector('.fh-ps-pick-pill');
                if (badge) badge.style.opacity = active ? '1' : '0';
                if (active && scrollIntoView && r.scrollIntoView) {
                    r.scrollIntoView({ block: 'nearest' });
                }
            });
        }
        function pickItem(item) {
            if (!item) return;
            if (hidden) hidden.value = String(item.id);
            input.value = '#' + item.id + ' · ' + item.name;
            toggleClear();
            hideDrop();
            if (typeof opts.onSelect === 'function') {
                opts.onSelect(item);
            }
        }
        function renderList(items, total, query) {
            applyDropShellTheme();
            var dk = isPsDark();
            lastItems = items || [];
            lastQuery = query || '';
            activeIdx = -1;
            if (!lastItems.length) {
                dropdown.innerHTML =
                    '<div style="padding:24px 16px;text-align:center;">' +
                    '  <div style="font-size:24px;margin-bottom:6px;">🔎</div>' +
                    '  <div style="font-size:13.5px;font-weight:700;color:' + (dk ? '#F8FAFC' : '#1E293B') + ';">Không tìm thấy sản phẩm phù hợp</div>' +
                    '  <div style="font-size:12px;color:' + (dk ? '#CBD5E1' : '#64748B') + ';margin-top:3px;">Thử gõ mã sản phẩm (VD: <strong>#1</strong>, <strong>#24</strong>) hoặc tên hãng (Samsung, LG, Sony, Apple...)</div>' +
                    '</div>';
                dropdown.style.display = 'block';
                positionDrop();
                return;
            }
            var shownCount = lastItems.length;
            var totalCount = (total && total >= shownCount) ? total : shownCount;
            var headerHtml =
                '<div style="display:flex;align-items:center;justify-content:space-between;gap:10px;padding:8px 14px;background:' + (dk ? '#1B273D' : '#F8FAFC') + ';border-bottom:1px solid ' + (dk ? '#2D3F59' : '#E2E8F0') + ';font-size:11.5px;color:' + (dk ? '#CBD5E1' : '#475569') + ';">' +
                '  <span><strong style="color:' + (dk ? '#F8FAFC' : '#0F172A') + ';">' + shownCount + '</strong> / ' + totalCount + ' sản phẩm' +
                (lastQuery ? ' khớp "<strong style="color:' + (dk ? '#FF7A88' : '#D70018') + ';">' + esc(lastQuery) + '</strong>"' : ' nổi bật') + '</span>' +
                '  <span style="color:' + (dk ? '#94A3B8' : '#94A3B8') + ';font-weight:600;">↑↓ di chuyển · Enter chọn · Esc đóng</span>' +
                '</div>';

            var rowsHtml = '';
            lastItems.forEach(function (it, idx) {
                var imgHtml = it.imageURL
                    ? '<img src="' + esc(it.imageURL) + '" alt="" style="width:50px;height:50px;object-fit:contain;border-radius:9px;border:1px solid ' + (dk ? '#334155' : '#E2E8F0') + ';background:#FFFFFF;padding:3px;flex-shrink:0;">'
                    : '<div style="width:50px;height:50px;border-radius:9px;background:' + (dk ? '#1E2C45' : '#F1F5F9') + ';border:1px solid ' + (dk ? '#334155' : '#E2E8F0') + ';display:flex;align-items:center;justify-content:center;font-size:18px;flex-shrink:0;">📦</div>';
                var inStock = Number(it.stock || 0) > 0;
                var stockBadge = inStock
                    ? '<span style="display:inline-flex;align-items:center;gap:4px;font-size:11px;font-weight:700;color:' + (dk ? '#6EE7B7' : '#047857') + ';background:' + (dk ? 'rgba(16,185,129,0.20)' : '#ECFDF5') + ';border:1px solid ' + (dk ? 'rgba(52,211,153,0.45)' : '#A7F3D0') + ';padding:1px 7px;border-radius:999px;">● Còn ' + it.stock + ' máy</span>'
                    : '<span style="display:inline-flex;align-items:center;gap:4px;font-size:11px;font-weight:700;color:' + (dk ? '#FECACA' : '#B91C1C') + ';background:' + (dk ? 'rgba(239,68,68,0.22)' : '#FEF2F2') + ';border:1px solid ' + (dk ? 'rgba(248,113,113,0.45)' : '#FECACA') + ';padding:1px 7px;border-radius:999px;">● Hết hàng</span>';

                rowsHtml +=
                    '<div class="fh-ps-row" data-idx="' + idx + '" style="display:flex;align-items:center;gap:12px;padding:10px 14px;border-bottom:1px solid ' + (dk ? '#263449' : '#F1F5F9') + ';border-left:3px solid transparent;cursor:pointer;background:' + (dk ? '#141D2F' : '#FFFFFF') + ';transition:background 0.12s, border-color 0.12s;">' +
                    imgHtml +
                    '<div style="min-width:0;flex:1;">' +
                    '  <div style="font-size:13.5px;font-weight:700;color:' + (dk ? '#F8FAFC' : '#0F172A') + ';line-height:1.35;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;">' +
                    '    <span style="display:inline-block;background:' + (dk ? 'rgba(239,68,68,0.22)' : '#FEF2F2') + ';color:' + (dk ? '#FF7A88' : '#D70018') + ';border:1px solid ' + (dk ? 'rgba(248,113,113,0.45)' : '#FECACA') + ';font-size:11px;font-weight:900;padding:0 6px;border-radius:5px;margin-right:6px;vertical-align:1px;">#' + esc(it.id) + '</span>' +
                    highlightText(it.name, lastQuery) +
                    '  </div>' +
                    '  <div style="margin-top:5px;display:flex;gap:7px;align-items:center;flex-wrap:wrap;">' +
                    '    <span style="font-size:11px;font-weight:600;color:' + (dk ? '#CBD5E1' : '#475569') + ';background:' + (dk ? '#1E2C45' : '#F1F5F9') + ';padding:1px 7px;border-radius:5px;">' + esc(it.categoryName || 'Điện máy') + '</span>' +
                    stockBadge +
                    '  </div>' +
                    '</div>' +
                    '<div style="text-align:right;flex-shrink:0;padding-left:6px;">' +
                    '  <div style="font-size:14px;font-weight:900;color:' + (dk ? '#FF7A88' : '#D70018') + ';white-space:nowrap;">' + fmtPrice(it.price) + '</div>' +
                    '  <div class="fh-ps-pick-pill" style="opacity:0;transition:opacity 0.12s;margin-top:3px;font-size:11px;font-weight:800;color:' + (dk ? '#FCA5A5' : '#B91C1C') + ';">Chọn sản phẩm &rarr;</div>' +
                    '</div>' +
                    '</div>';
            });

            var footerHtml = (totalCount > shownCount)
                ? '<div style="padding:8px 14px;background:' + (dk ? '#1B273D' : '#F8FAFC') + ';border-top:1px solid ' + (dk ? '#2D3F59' : '#E2E8F0') + ';font-size:11.5px;color:' + (dk ? '#CBD5E1' : '#64748B') + ';text-align:center;font-weight:600;">' +
                  'Còn thêm <strong style="color:' + (dk ? '#F8FAFC' : '#0F172A') + ';">' + (totalCount - shownCount) + '</strong> sản phẩm khác — gõ thêm tên hoặc mã <strong>#ID</strong> để lọc chính xác hơn' +
                  '</div>'
                : '';

            dropdown.innerHTML = headerHtml + '<div class="fh-ps-scroll" style="overflow-y:auto;max-height:320px;">' + rowsHtml + '</div>' + footerHtml;
            dropdown.querySelectorAll('.fh-ps-row').forEach(function (row) {
                var i = parseInt(row.getAttribute('data-idx'), 10);
                row.addEventListener('mouseenter', function () {
                    activeIdx = i;
                    highlightActive(false);
                });
                row.addEventListener('mousedown', function (ev) {
                    ev.preventDefault();
                    pickItem(lastItems[i]);
                });
            });
            dropdown.style.display = 'block';
            positionDrop();
        }

        function doSearch(query) {
            var mySeq = ++reqSeq;
            var url = '/products/quick-search?limit=' + encodeURIComponent(opts.limit || 12) +
                '&q=' + encodeURIComponent(query || '');
            var ex = typeof opts.excludeIds === 'function' ? opts.excludeIds() : opts.excludeIds;
            if (ex) url += '&excludeIds=' + encodeURIComponent(ex);

            fetch(url, { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (data) {
                    if (mySeq !== reqSeq || !data) return;
                    renderList(data.items || [], data.total || 0, query || '');
                })
                .catch(function () {});
        }

        input.addEventListener('focus', function () {
            var q = (hidden && hidden.value && input.value.indexOf('#' + hidden.value + ' · ') === 0) ? '' : input.value.trim();
            doSearch(q);
        });
        input.addEventListener('input', function () {
            if (hidden) hidden.value = '';
            toggleClear();
            if (typeof opts.onInputChange === 'function') opts.onInputChange(input.value);
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(function () {
                doSearch(input.value.trim());
            }, 120);
        });
        input.addEventListener('keydown', function (ev) {
            if (dropdown.style.display === 'none') return;
            if (ev.key === 'ArrowDown') {
                ev.preventDefault();
                if (lastItems.length) {
                    activeIdx = (activeIdx + 1) % lastItems.length;
                    highlightActive(true);
                }
            } else if (ev.key === 'ArrowUp') {
                ev.preventDefault();
                if (lastItems.length) {
                    activeIdx = (activeIdx - 1 + lastItems.length) % lastItems.length;
                    highlightActive(true);
                }
            } else if (ev.key === 'Enter' && activeIdx >= 0 && lastItems[activeIdx]) {
                ev.preventDefault();
                pickItem(lastItems[activeIdx]);
            } else if (ev.key === 'Escape') {
                hideDrop();
            }
        });
        if (clearBtn) {
            clearBtn.addEventListener('click', function () {
                input.value = '';
                if (hidden) hidden.value = '';
                toggleClear();
                if (typeof opts.onClear === 'function') opts.onClear();
                input.focus();
            });
        }
        window.addEventListener('resize', positionDrop);
        window.addEventListener('scroll', positionDrop, true);
        document.addEventListener('click', function (ev) {
            var wrap = input.parentElement;
            if (wrap && !wrap.contains(ev.target) && !dropdown.contains(ev.target)) {
                hideDrop();
            }
        });
        toggleClear();
        return { clear: function () { if (clearBtn) clearBtn.click(); } };
    };

    // ======================================================================
    // 1. TOAST NOTIFICATION (250-350ms slide từ góc phải màn hình)
    // ======================================================================
    function getToastContainer() {
        var container = document.getElementById('fhToastContainer');
        if (!container) {
            container = document.createElement('div');
            container.id = 'fhToastContainer';
            container.className = 'fh-toast-container';
            document.body.appendChild(container);
        }
        return container;
    }

    window.fhToast = function (message, type, options) {
        if (!message) return;
        var opts = options || {};
        var kind = type === 'error' ? 'error' : (type === 'info' ? 'info' : 'success');
        var iconChar = kind === 'error' ? '!' : (kind === 'info' ? 'i' : '✓');
        var container = getToastContainer();

        var toast = document.createElement('div');
        toast.className = 'fh-toast fh-toast--' + kind;
        toast.innerHTML =
            '<span class="fh-toast-icon">' + iconChar + '</span>' +
            '<div class="fh-toast-body"></div>' +
            '<button type="button" class="fh-toast-close" aria-label="Đóng">&times;</button>';

        var bodyEl = toast.querySelector('.fh-toast-body');
        if (opts.title) {
            var titleDiv = document.createElement('div');
            titleDiv.style.cssText = 'font-weight:800;font-size:12.5px;margin-bottom:2px;';
            titleDiv.textContent = opts.title;
            bodyEl.appendChild(titleDiv);
        }
        var msgDiv = document.createElement('div');
        msgDiv.textContent = message;
        bodyEl.appendChild(msgDiv);

        var removeToast = function () {
            if (toast.classList.contains('fh-toast-hide')) return;
            toast.classList.remove('fh-toast-show');
            toast.classList.add('fh-toast-hide');
            setTimeout(function () {
                if (toast.parentNode) toast.parentNode.removeChild(toast);
            }, 320);
        };

        if (opts.actionLabel && (opts.actionUrl || typeof opts.onAction === 'function')) {
            var actionWrap = document.createElement('div');
            actionWrap.style.marginTop = '7px';
            var actionEl = opts.actionUrl ? document.createElement('a') : document.createElement('button');
            if (opts.actionUrl) {
                actionEl.href = opts.actionUrl;
            } else {
                actionEl.type = 'button';
            }
            actionEl.textContent = opts.actionLabel;
            actionEl.style.cssText =
                'display:inline-flex;align-items:center;gap:4px;padding:4px 10px;border-radius:6px;' +
                'background:#D70018;color:#FFFFFF;font-size:11.5px;font-weight:800;text-decoration:none;' +
                'border:none;cursor:pointer;';
            actionEl.addEventListener('click', function (e) {
                if (typeof opts.onAction === 'function') {
                    e.preventDefault();
                    opts.onAction();
                }
                removeToast();
            });
            actionWrap.appendChild(actionEl);
            bodyEl.appendChild(actionWrap);
        }

        toast.querySelector('.fh-toast-close').addEventListener('click', removeToast);
        container.appendChild(toast);

        requestAnimationFrame(function () {
            requestAnimationFrame(function () {
                toast.classList.add('fh-toast-show');
            });
        });

        var ttl = opts.duration || (opts.actionLabel ? 7000 : 3600);
        setTimeout(removeToast, ttl);
    };

    // ======================================================================
    // 2. MODAL XÁC NHẬN CÓ ANIMATION (200-300ms)
    // ======================================================================
    window.fhConfirm = function (message, onConfirm) {
        var backdrop = document.createElement('div');
        backdrop.className = 'fh-modal-backdrop';
        backdrop.innerHTML =
            '<div class="fh-modal-dialog" role="dialog" aria-modal="true">' +
            '  <div class="fh-modal-title">⚠️ Xác nhận thao tác</div>' +
            '  <div class="fh-modal-msg"></div>' +
            '  <div class="fh-modal-actions">' +
            '    <button type="button" class="fh-modal-btn" data-action="cancel">Hủy bỏ</button>' +
            '    <button type="button" class="fh-modal-btn fh-modal-btn-danger" data-action="ok">Xác nhận</button>' +
            '  </div>' +
            '</div>';
        backdrop.querySelector('.fh-modal-msg').textContent = message || 'Bạn có chắc chắn muốn thực hiện thao tác này?';

        var close = function (confirmed) {
            backdrop.classList.remove('is-open');
            document.removeEventListener('keydown', onKey);
            setTimeout(function () {
                if (backdrop.parentNode) backdrop.parentNode.removeChild(backdrop);
                if (confirmed && typeof onConfirm === 'function') {
                    onConfirm();
                }
            }, 220);
        };

        var onKey = function (e) {
            if (e.key === 'Escape') close(false);
        };

        backdrop.addEventListener('click', function (e) {
            if (e.target === backdrop) close(false);
        });
        backdrop.querySelector('[data-action="cancel"]').addEventListener('click', function () { close(false); });
        backdrop.querySelector('[data-action="ok"]').addEventListener('click', function () { close(true); });
        document.addEventListener('keydown', onKey);

        document.body.appendChild(backdrop);
        requestAnimationFrame(function () {
            requestAnimationFrame(function () {
                backdrop.classList.add('is-open');
            });
        });
    };

    // ======================================================================
    // 3. SCROLL REVEAL (400-600ms)
    // ======================================================================
    var revealObserver = null;
    window.fhRefreshReveal = function () {
        var items = document.querySelectorAll('.fh-reveal:not(.fh-revealed)');
        if (!items.length) return;

        if (!('IntersectionObserver' in window)) {
            items.forEach(function (el) { el.classList.add('fh-revealed'); });
            return;
        }

        if (!revealObserver) {
            revealObserver = new IntersectionObserver(function (entries) {
                entries.forEach(function (entry) {
                    if (entry.isIntersecting) {
                        entry.target.classList.add('fh-revealed');
                        revealObserver.unobserve(entry.target);
                    }
                });
            }, { threshold: 0.08, rootMargin: '0px 0px -24px 0px' });
        }

        items.forEach(function (el, idx) {
            if (!el.style.transitionDelay && el.classList.contains('cps-product-card')) {
                el.style.transitionDelay = ((idx % 5) * 45) + 'ms';
            }
            revealObserver.observe(el);
        });
    };

    // ======================================================================
    // 4. NUMBER COUNT ANIMATION (800-1200ms) — Dashboard Admin & Thống kê
    // ======================================================================
    window.fhAnimateNumbers = function () {
        var nodes = document.querySelectorAll('.kpi-value > span:first-child, .stat .num, .stat-val, [data-countup]');
        if (!nodes.length) return;

        nodes.forEach(function (el) {
            if (el.dataset.counted === '1') return;
            var raw = (el.textContent || '').trim();
            // Chỉ animate nếu chuỗi chỉ chứa chữ số, dấu chấm/phẩy phân cách nghìn và hậu tố tùy chọn (đ, ₫, %)
            var match = raw.match(/^([\d.,]+)(\s*(?:đ|₫|%)?)$/i);
            if (!match) return;

            var numStr = match[1].replace(/[.,]/g, '');
            var target = parseInt(numStr, 10);
            if (!isFinite(target) || target <= 0) return;

            var suffix = match[2] || '';
            el.dataset.counted = '1';
            var duration = 1000;
            var startTime = null;

            var step = function (ts) {
                if (!startTime) startTime = ts;
                var progress = Math.min((ts - startTime) / duration, 1);
                var eased = 1 - Math.pow(1 - progress, 3); // easeOutCubic
                var current = Math.round(target * eased);
                el.textContent = current.toLocaleString('vi-VN') + suffix;
                if (progress < 1) {
                    requestAnimationFrame(step);
                } else {
                    el.textContent = raw;
                }
            };
            requestAnimationFrame(step);
        });
    };

    // ======================================================================
    // 5. KHỞI TẠO KHI DOM SẴN SÀNG
    // ======================================================================
    document.addEventListener('DOMContentLoaded', function () {
        // 5a. Nâng cấp các form có onsubmit="return confirm('...')" sang Modal có animation
        document.querySelectorAll('form[onsubmit]').forEach(function (form) {
            var attr = form.getAttribute('onsubmit') || '';
            var m = attr.match(/confirm\((['"])([\s\S]*?)\1\)/);
            if (!m) return;
            var msg = m[2].replace(/\\n/g, '\n');
            form.removeAttribute('onsubmit');
            form.addEventListener('submit', function (e) {
                if (form.dataset.fhConfirmed === '1') {
                    form.dataset.fhConfirmed = '';
                    return;
                }
                e.preventDefault();
                window.fhConfirm(msg, function () {
                    form.dataset.fhConfirmed = '1';
                    var submitBtn = form.querySelector('button[type="submit"], input[type="submit"]');
                    if (submitBtn && !submitBtn.disabled) {
                        submitBtn.disabled = true;
                        submitBtn.dataset.originalText = submitBtn.innerHTML || submitBtn.value;
                        if (submitBtn.tagName === 'BUTTON') {
                            submitBtn.innerHTML = '<span>⏳ Đang xử lý...</span>';
                        }
                    }
                    form.submit();
                });
            });
        });

        // 5b. Chống bấm đúp gửi form
        document.querySelectorAll('form').forEach(function (form) {
            form.addEventListener('submit', function (e) {
                if (e.defaultPrevented) return;
                if (form.dataset.ajaxForm === 'true') return;

                var submitBtn = form.querySelector('button[type="submit"], input[type="submit"]');
                if (submitBtn && !submitBtn.disabled) {
                    setTimeout(function () {
                        submitBtn.disabled = true;
                        submitBtn.dataset.originalText = submitBtn.innerHTML || submitBtn.value;
                        if (submitBtn.tagName === 'BUTTON') {
                            submitBtn.innerHTML = '<span>⏳ Đang xử lý...</span>';
                        }
                    }, 10);
                }
            });
        });

        // 5c. Khôi phục nút khi bấm Back (bfcache)
        window.addEventListener('pageshow', function (e) {
            if (!e.persisted) return;
            document.querySelectorAll('button[disabled], input[type="submit"][disabled]').forEach(function (btn) {
                if (btn.dataset.originalText !== undefined) {
                    if (btn.tagName === 'BUTTON') { btn.innerHTML = btn.dataset.originalText; }
                    btn.disabled = false;
                }
            });
        });

        // 5d. Mobile navbar toggle
        var toggleBtn = document.getElementById('mobile-nav-toggle');
        var navMenu = document.getElementById('nav-menu-wrapper');
        if (toggleBtn && navMenu) {
            toggleBtn.addEventListener('click', function () {
                navMenu.classList.toggle('show');
                toggleBtn.setAttribute('aria-expanded', navMenu.classList.contains('show'));
            });
        }

        // 5e. Tự động hiển thị Toast từ các thông báo alert sẵn có của server
        document.querySelectorAll('.alert.alert-success, .alert.alert-danger, .alert-error').forEach(function (alertEl) {
            var text = (alertEl.textContent || '').trim();
            if (!text) return;
            var isErr = alertEl.classList.contains('alert-danger') || alertEl.classList.contains('alert-error');
            window.fhToast(text, isErr ? 'error' : 'success');
        });

        // 5f. Hiệu ứng rung input khi nhập sai (invalid)
        document.addEventListener('invalid', function (e) {
            var el = e.target;
            if (!el || !el.classList) return;
            el.classList.remove('fh-input-shake');
            void el.offsetWidth;
            el.classList.add('fh-input-shake');
            el.addEventListener('animationend', function onEnd() {
                el.classList.remove('fh-input-shake');
                el.removeEventListener('animationend', onEnd);
            });
        }, true);

        // 5g. Khởi chạy Scroll Reveal & Number Count
        window.fhRefreshReveal();
        window.fhAnimateNumbers();
    });

    // ======================================================================
    // 6. REALTIME LIVE SYNC HELPER (Đồng bộ 2 chiều Quản trị <-> Khách hàng không cần F5)
    // ======================================================================
    window.fhLiveSync = function (opts) {
        if (!opts || !opts.signatureUrl) return null;
        var intervalMs = opts.intervalMs || 2200;
        var targetIds = Array.isArray(opts.targetIds)
            ? opts.targetIds
            : (opts.targetId ? [opts.targetId] : []);
        var reloadPage = Boolean(opts.reloadPage);
        var lastSig = null;
        var lastData = null;
        var inFlight = false;
        var pendingSwapData = null;

        function isTypingInRegion() {
            if (typeof opts.shouldSkipSwap === 'function' && opts.shouldSkipSwap()) {
                return true;
            }
            var active = document.activeElement;
            if (!active) return false;
            var tag = active.tagName;
            if (tag !== 'INPUT' && tag !== 'TEXTAREA' && tag !== 'SELECT') return false;
            if (!targetIds.length) return true;
            return targetIds.some(function (id) {
                var container = document.getElementById(id);
                return container && container.contains(active);
            });
        }

        function performUpdate(data, prevData) {
            if (reloadPage) {
                if (typeof opts.onBeforeReload === 'function') {
                    opts.onBeforeReload(data, prevData);
                }
                window.location.reload();
                return;
            }
            if (!targetIds.length) {
                if (typeof opts.onChange === 'function') {
                    opts.onChange(data, prevData);
                }
                return;
            }

            fetch(window.location.href, {
                headers: { 'X-Requested-With': 'XMLHttpRequest' },
                credentials: 'same-origin'
            })
            .then(function (r) { return r.ok ? r.text() : null; })
            .then(function (html) {
                if (!html) return;
                var doc = new DOMParser().parseFromString(html, 'text/html');
                var swappedAny = false;
                targetIds.forEach(function (id) {
                    var nextEl = doc.getElementById(id);
                    var curEl = document.getElementById(id);
                    if (nextEl && curEl) {
                        curEl.innerHTML = nextEl.innerHTML;
                        swappedAny = true;
                    }
                });
                if (swappedAny) {
                    if (window.fhRefreshReveal) window.fhRefreshReveal();
                    if (typeof opts.onAfterSwap === 'function') {
                        opts.onAfterSwap(data, prevData);
                    }
                }
            })
            .catch(function () {});
        }

        function poll() {
            if (inFlight || document.hidden) return;
            inFlight = true;
            fetch(opts.signatureUrl, {
                headers: {
                    'Accept': 'application/json',
                    'X-Requested-With': 'XMLHttpRequest'
                },
                credentials: 'same-origin'
            })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (data) {
                if (!data || !data.signature) return;
                if (lastSig === null) {
                    lastSig = data.signature;
                    lastData = data;
                    return;
                }
                if (data.signature !== lastSig) {
                    var prev = lastData;
                    if (isTypingInRegion()) {
                        pendingSwapData = { data: data, prev: prev };
                        return;
                    }
                    lastSig = data.signature;
                    lastData = data;
                    pendingSwapData = null;
                    performUpdate(data, prev);
                }
            })
            .catch(function () {})
            .finally(function () { inFlight = false; });
        }

        document.addEventListener('focusout', function () {
            if (pendingSwapData && !isTypingInRegion()) {
                var snap = pendingSwapData;
                pendingSwapData = null;
                lastSig = snap.data.signature;
                lastData = snap.data;
                performUpdate(snap.data, snap.prev);
            }
        });

        poll();
        var timer = setInterval(poll, intervalMs);
        document.addEventListener('visibilitychange', function () {
            if (!document.hidden) poll();
        });
        window.addEventListener('focus', poll);
        return { stop: function () { clearInterval(timer); }, pollNow: poll };
    };

    // ======================================================================
    // 7. HIỆU ỨNG CON TRỎ CHUỘT "🤖 Agent tự động" (CHO CẢ KHÁCH, ADMIN & NV)
    // ======================================================================
    (function initAgentCursorEngine() {
        var styleInjected = false;
        var cursorEl = null;
        var labelEl = null;
        var subEl = null;
        var hideTimer = null;

        function ensureCursorStyles() {
            if (styleInjected) return;
            styleInjected = true;
            var style = document.createElement('style');
            style.textContent =
                '.fh-agent-cursor{position:fixed;left:0;top:0;z-index:10050;pointer-events:none;opacity:0;transform:translate3d(-120px,-120px,0);transition:transform 680ms cubic-bezier(0.22,1,0.36,1),opacity 240ms ease;will-change:transform,opacity;}' +
                '.fh-agent-cursor.visible{opacity:1;}' +
                '.fh-agent-cursor-arrow{width:26px;height:26px;filter:drop-shadow(0 4px 10px rgba(215,0,24,0.45));transition:transform 160ms ease;}' +
                '.fh-agent-cursor.clicking .fh-agent-cursor-arrow{transform:scale(0.82);}' +
                '.fh-agent-cursor-tag{position:absolute;left:22px;top:16px;display:inline-flex;flex-direction:column;gap:1px;background:linear-gradient(135deg,#111827 0%,#B91C1C 100%);color:#FFFFFF;padding:6px 12px;border-radius:10px;border:1.5px solid rgba(255,255,255,0.85);box-shadow:0 10px 26px rgba(15,23,42,0.32);white-space:nowrap;max-width:300px;}' +
                '.fh-agent-cursor-title{display:inline-flex;align-items:center;gap:6px;font-size:11.5px;font-weight:900;letter-spacing:0.01em;}' +
                '.fh-agent-cursor-dot{width:7px;height:7px;border-radius:50%;background:#4ADE80;box-shadow:0 0 0 3px rgba(74,222,128,0.35);animation:fhAgentPulse 1.1s infinite;}' +
                '.fh-agent-cursor-sub{font-size:11px;font-weight:600;color:#FEF08A;overflow:hidden;text-overflow:ellipsis;}' +
                '.fh-agent-ripple{position:fixed;width:28px;height:28px;border-radius:50%;border:3px solid #D70018;background:rgba(254,240,138,0.35);pointer-events:none;z-index:10049;transform:translate(-50%,-50%) scale(0.3);opacity:1;transition:transform 460ms ease-out,opacity 460ms ease-out;}' +
                '.fh-agent-target-glow{outline:2.5px solid #D70018 !important;box-shadow:0 0 0 5px rgba(215,0,24,0.18) !important;transition:box-shadow 300ms ease,outline 300ms ease;}' +
                '@keyframes fhAgentPulse{0%,100%{transform:scale(1);opacity:1;}50%{transform:scale(1.35);opacity:0.65;}}';
            document.head.appendChild(style);
        }

        function ensureCursorEl() {
            ensureCursorStyles();
            if (cursorEl && document.body.contains(cursorEl)) return cursorEl;
            cursorEl = document.createElement('div');
            cursorEl.className = 'fh-agent-cursor';
            cursorEl.setAttribute('aria-hidden', 'true');
            cursorEl.innerHTML =
                '<svg class="fh-agent-cursor-arrow" viewBox="0 0 24 24" fill="#D70018" stroke="#FFFFFF" stroke-width="1.8" stroke-linejoin="round">' +
                '<path d="M4 2l16 10-7.2 1.8L9.5 21 4 2z"/></svg>' +
                '<div class="fh-agent-cursor-tag">' +
                '  <span class="fh-agent-cursor-title"><span class="fh-agent-cursor-dot"></span><span class="fh-ac-label">🤖 Agent tự động</span></span>' +
                '  <span class="fh-agent-cursor-sub">Đang thao tác tự động...</span>' +
                '</div>';
            document.body.appendChild(cursorEl);
            labelEl = cursorEl.querySelector('.fh-ac-label');
            subEl = cursorEl.querySelector('.fh-agent-cursor-sub');
            return cursorEl;
        }

        function spawnRipple(x, y) {
            var r = document.createElement('div');
            r.className = 'fh-agent-ripple';
            r.style.left = x + 'px';
            r.style.top = y + 'px';
            document.body.appendChild(r);
            requestAnimationFrame(function () {
                r.style.transform = 'translate(-50%,-50%) scale(2.2)';
                r.style.opacity = '0';
            });
            setTimeout(function () {
                if (r.parentNode) r.parentNode.removeChild(r);
            }, 500);
        }

        function resolveCoords(target) {
            if (!target) {
                return { x: Math.round(window.innerWidth * 0.6), y: Math.round(window.innerHeight * 0.35), el: null };
            }
            if (typeof target === 'object' && typeof target.x === 'number' && typeof target.y === 'number') {
                return { x: target.x, y: target.y, el: null };
            }
            var el = (typeof target === 'string') ? document.querySelector(target) : target;
            if (!el || !el.getBoundingClientRect) {
                return { x: Math.round(window.innerWidth * 0.6), y: Math.round(window.innerHeight * 0.35), el: null };
            }
            var rect = el.getBoundingClientRect();
            if (rect.width === 0 && rect.height === 0) {
                return { x: Math.round(window.innerWidth * 0.6), y: Math.round(window.innerHeight * 0.35), el: null };
            }
            return {
                x: Math.max(16, Math.min(window.innerWidth - 180, Math.round(rect.left + rect.width * 0.5))),
                y: Math.max(16, Math.min(window.innerHeight - 70, Math.round(rect.top + rect.height * 0.5))),
                el: el
            };
        }

        window.fhRunAgentCursor = function (steps, onComplete) {
            if (!Array.isArray(steps) || !steps.length) {
                if (typeof onComplete === 'function') onComplete();
                return;
            }
            if (hideTimer) {
                clearTimeout(hideTimer);
                hideTimer = null;
            }
            var el = ensureCursorEl();
            var startX = Math.round(window.innerWidth * 0.5);
            var startY = Math.round(window.innerHeight * 0.5);
            el.style.transition = 'none';
            el.style.transform = 'translate3d(' + startX + 'px,' + startY + 'px,0)';
            void el.offsetWidth;
            el.style.transition = 'transform 1050ms cubic-bezier(0.22,1,0.36,1),opacity 280ms ease';
            el.classList.add('visible');

            var idx = 0;
            function nextStep() {
                if (idx >= steps.length) {
                    hideTimer = setTimeout(function () {
                        el.classList.remove('visible');
                        if (typeof onComplete === 'function') onComplete();
                    }, 900);
                    return;
                }
                var st = steps[idx++];
                var rawTarget = (typeof st.target === 'function') ? st.target() : st.target;
                var targetEl = (typeof rawTarget === 'string') ? document.querySelector(rawTarget) : (rawTarget && rawTarget.getBoundingClientRect ? rawTarget : null);
                if (targetEl && targetEl.scrollIntoView) {
                    try { targetEl.scrollIntoView({ behavior: 'smooth', block: 'center' }); } catch (e) {}
                }
                setTimeout(function () {
                    var pos = resolveCoords(targetEl || rawTarget);
                    if (labelEl) labelEl.textContent = st.title || '🤖 Agent tự động';
                    if (subEl) subEl.textContent = st.label || 'Đang thao tác tự động...';

                    el.style.transform = 'translate3d(' + pos.x + 'px,' + pos.y + 'px,0)';
                    setTimeout(function () {
                        if (st.click !== false) {
                            el.classList.add('clicking');
                            spawnRipple(pos.x, pos.y);
                            if (pos.el) {
                                pos.el.classList.add('fh-agent-target-glow');
                                setTimeout(function () {
                                    if (pos.el) pos.el.classList.remove('fh-agent-target-glow');
                                }, 1200);
                            }
                            setTimeout(function () { el.classList.remove('clicking'); }, 240);
                        }
                        if (typeof st.onArrive === 'function') {
                            try { st.onArrive(pos.el); } catch (e) {}
                        }
                        setTimeout(nextStep, st.holdMs || 1300);
                    }, 1100);
                }, targetEl ? 380 : 60);
            }
            requestAnimationFrame(nextStep);
        };
    })();

    // ======================================================================
    // 8. ENGINE THAO TÁC THỰC TẾ TỪNG BƯỚC NHƯ NGƯỜI THẬT (KHÁCH HÀNG & ADMIN)
    // ======================================================================
    (function initRealStepByStepAgentWorkflow() {
        var ADMIN_FLOW_KEY = 'fh_agent_admin_flow_v1';
        var CUST_FLOW_KEY = 'fh_agent_customer_flow_v1';
        var MAX_FLOW_AGE_MS = 15 * 60 * 1000;

        function readJson(key) {
            try {
                var raw = sessionStorage.getItem(key);
                if (!raw) return null;
                var obj = JSON.parse(raw);
                if (!obj || !obj.active || (Date.now() - (obj.startedAt || 0) > MAX_FLOW_AGE_MS)) {
                    sessionStorage.removeItem(key);
                    return null;
                }
                return obj;
            } catch (e) {
                return null;
            }
        }
        function saveJson(key, obj) {
            try { sessionStorage.setItem(key, JSON.stringify(obj)); } catch (e) {}
        }
        var activeCountdownTimer = null;
        function clearCountdown() {
            if (activeCountdownTimer) {
                clearInterval(activeCountdownTimer);
                activeCountdownTimer = null;
            }
        }
        function clearAllFlows() {
            clearCountdown();
            try {
                sessionStorage.removeItem(ADMIN_FLOW_KEY);
                sessionStorage.removeItem(CUST_FLOW_KEY);
            } catch (e) {}
            removeStatusBar();
        }
        function formatCountdownSec(s) {
            var total = Math.max(0, Math.round(s));
            if (total < 60) return total + 's';
            var m = Math.floor(total / 60);
            var rem = total % 60;
            return m + ' phút' + (rem > 0 ? (' ' + rem + 's') : '');
        }
        function waitWithCountdown(seconds, buildText, flowKey, onDone) {
            clearCountdown();
            var remaining = Math.max(1, Math.round(seconds));
            showStatusBar(buildText(remaining));
            activeCountdownTimer = setInterval(function () {
                if (!readJson(flowKey)) {
                    clearCountdown();
                    return;
                }
                remaining--;
                if (remaining <= 0) {
                    clearCountdown();
                    if (typeof onDone === 'function') onDone();
                } else {
                    showStatusBar(buildText(remaining));
                }
            }, 1000);
        }

        function showStatusBar(text) {
            var bar = document.getElementById('fhAgentWorkflowBanner');
            if (!bar) {
                bar = document.createElement('div');
                bar.id = 'fhAgentWorkflowBanner';
                bar.style.cssText = 'position:fixed;top:14px;left:50%;transform:translateX(-50%);z-index:10060;background:linear-gradient(135deg,#111827 0%,#B91C1C 100%);color:#FFFFFF;padding:9px 16px;border-radius:999px;border:1.5px solid rgba(255,255,255,0.85);box-shadow:0 12px 28px rgba(15,23,42,0.34);display:flex;align-items:center;gap:12px;font-size:12.5px;font-weight:800;max-width:92vw;';
                bar.innerHTML =
                    '<span style="width:9px;height:9px;border-radius:50%;background:#4ADE80;box-shadow:0 0 0 3px rgba(74,222,128,0.35);flex-shrink:0;"></span>' +
                    '<span id="fhAgentBannerText" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"></span>' +
                    '<button type="button" id="fhStopAgentBtn" style="background:rgba(255,255,255,0.2);color:#FFFFFF;border:1px solid rgba(255,255,255,0.45);border-radius:999px;padding:3px 10px;font-size:11px;font-weight:800;cursor:pointer;flex-shrink:0;">✕ Dừng</button>';
                document.body.appendChild(bar);
                var stopBtn = document.getElementById('fhStopAgentBtn');
                if (stopBtn) {
                    stopBtn.addEventListener('click', function () {
                        clearAllFlows();
                        if (window.fhToast) window.fhToast('Đã dừng AI Agent thao tác tự động.', 'info');
                    });
                }
            }
            var txt = document.getElementById('fhAgentBannerText');
            if (txt) txt.textContent = text;
        }

        function removeStatusBar() {
            var bar = document.getElementById('fhAgentWorkflowBanner');
            if (bar && bar.parentNode) bar.parentNode.removeChild(bar);
        }

        function getCsrfParam() {
            var inp = document.querySelector('input[name="_csrf"]');
            return inp ? inp.value : '';
        }

        function typeHumanLike(inputEl, text, charDelayMs, onDone) {
            if (!inputEl) {
                if (typeof onDone === 'function') onDone();
                return;
            }
            var str = String(text || '');
            var delay = charDelayMs || 165;
            inputEl.focus();
            inputEl.value = '';
            inputEl.dispatchEvent(new Event('input', { bubbles: true }));
            var pos = 0;
            function stepChar() {
                if (pos >= str.length) {
                    inputEl.dispatchEvent(new Event('change', { bubbles: true }));
                    if (typeof onDone === 'function') onDone();
                    return;
                }
                inputEl.value += str.charAt(pos++);
                inputEl.dispatchEvent(new Event('input', { bubbles: true }));
                setTimeout(stepChar, delay);
            }
            setTimeout(stepChar, 260);
        }

        // ------------------------------------------------------------------
        // A. LUỒNG QUẢN TRỊ (HUMAN-IN-THE-LOOP THỰC TẾ): CHỈ TỰ ĐỘNG DUYỆT ĐƠN CHỜ XÁC NHẬN -> CHỜ XỬ LÝ
        //    (BƯỚC ĐANG GIAO & HOÀN TẤT BẮT BUỘC ADMIN/NHÂN VIÊN THAO TÁC THỦ CÔNG THEO GIAO NHẬN THỰC TẾ)
        // ------------------------------------------------------------------
        function executeAdminStep() {
            var state = readJson(ADMIN_FLOW_KEY);
            if (!state) return;

            var path = window.location.pathname || '';

            // Đang ở trang danh sách /admin/orders
            if (path === '/admin/orders' || path === '/admin/orders/') {
                if (state.orderId) {
                    var targetId = state.orderId;
                    var detailLink = document.querySelector('a[href="/admin/orders/' + targetId + '"]');
                    var orderRow = detailLink ? detailLink.closest('tr') : null;
                    waitWithCountdown(7, function (s) {
                        return '🤖 Agent tự động: Phát hiện đơn #' + targetId + ' — Di chuyển mở chi tiết sau ' + s + 's...';
                    }, ADMIN_FLOW_KEY, function () {
                        if (detailLink) {
                            var steps = [];
                            if (orderRow) {
                                steps.push({
                                    target: orderRow,
                                    title: '🤖 Agent tự động',
                                    label: 'Đang xem thông tin đơn hàng #' + targetId + '...',
                                    click: false,
                                    holdMs: 2200
                                });
                            }
                            steps.push({
                                target: detailLink,
                                title: '🤖 Agent tự động',
                                label: 'Bấm "Xem chi tiết" đơn hàng #' + targetId + '...',
                                click: true,
                                holdMs: 1500,
                                onArrive: function (el) {
                                    setTimeout(function () {
                                        if (!readJson(ADMIN_FLOW_KEY)) return;
                                        if (el && el.href) window.location.href = el.href;
                                    }, 1100);
                                }
                            });
                            window.fhRunAgentCursor(steps);
                        } else {
                            if (!readJson(ADMIN_FLOW_KEY)) return;
                            window.location.href = '/admin/orders/' + targetId;
                        }
                    });
                    return;
                }

                // Vừa xử lý xong 1 đơn -> kiểm tra đơn chờ tiếp theo
                showStatusBar('🤖 Agent tự động: Đang kiểm tra đơn chờ tiếp theo...');
                fetch('/admin/orders/agent-next-target?ignoreDelay=' + (state.ignoreDelay ? 'true' : 'false'), {
                    headers: { 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
                    credentials: 'same-origin'
                })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (next) {
                    var cur = readJson(ADMIN_FLOW_KEY);
                    if (!cur) return;
                    var doneList = cur.processedIds || [];
                    if (next && next.found && next.orderId && doneList.indexOf(next.orderId) === -1) {
                        cur.orderId = next.orderId;
                        cur.startedAt = Date.now();
                        saveJson(ADMIN_FLOW_KEY, cur);
                        waitWithCountdown(6, function (s) {
                            return '🤖 Agent tự động: Chuyển sang xử lý đơn tiếp theo #' + next.orderId + ' sau ' + s + 's...';
                        }, ADMIN_FLOW_KEY, executeAdminStep);
                    } else {
                        var totalDone = doneList.length;
                        clearAllFlows();
                        if (window.fhToast) {
                            window.fhToast(
                                totalDone > 0
                                    ? ('AI Agent đã tự động kiểm tra & xác nhận xong ' + totalDone + ' đơn chờ duyệt sang Chờ xử lý! Khâu giao hàng & hoàn tất sẽ do nhân viên/Admin xác nhận theo thực tế.')
                                    : 'Không còn đơn Chờ xác nhận nào cần AI Agent duyệt.',
                                'success',
                                { title: '🤖 AI Agent duyệt đơn hoàn tất' }
                            );
                        }
                    }
                })
                .catch(function () { clearAllFlows(); });
                return;
            }

            // Đang ở trang chi tiết hóa đơn /admin/orders/{id}
            var detailMatch = path.match(/^\/admin\/orders\/(\d+)$/);
            if (detailMatch) {
                var curOrderId = parseInt(detailMatch[1], 10);
                if (state.orderId && curOrderId !== state.orderId) {
                    return;
                }
                state.orderId = curOrderId;
                saveJson(ADMIN_FLOW_KEY, state);

                // Mô hình Bán tự động thực tế (Human-in-the-loop):
                // AI Agent CHỈ tự động kiểm tra & xác nhận đơn ở trạng thái Chờ xác nhận (PENDING_CONFIRMATION -> PENDING).
                // Khâu Bàn giao vận chuyển (SHIPPING) và Xác nhận giao thành công / thu tiền (COMPLETED) bắt buộc Admin/Nhân viên thao tác thủ công!
                var detailMain = document.getElementById('adminOrderDetailLive');
                var updatedMs = detailMain ? parseInt(detailMain.getAttribute('data-order-updated-ms') || '0', 10) : 0;
                var delayMin = detailMain ? parseInt(detailMain.getAttribute('data-delay-minutes') || '15', 10) : 15;
                var elapsedSec = (updatedMs > 0) ? Math.max(0, Math.floor((Date.now() - updatedMs) / 1000)) : 0;

                var confirmStatusInput = document.querySelector('form input[name="status"][value="PENDING"]');
                var targetForm = null;
                var actionLabel = '';
                var actionNote = '';
                var waitSeconds = 18;
                var waitReason = '';
                var inspectLabel = '';
                var isConfirmStep = false;

                if (confirmStatusInput && confirmStatusInput.form) {
                    isConfirmStep = true;
                    targetForm = confirmStatusInput.form;
                    actionLabel = 'Bấm "Xác nhận đơn hàng" #' + curOrderId;
                    actionNote = '🤖 AI Agent đã đợi hết thời gian cho khách kiểm tra/hủy đơn & tự động xác nhận đơn sang Chờ xử lý (khâu giao hàng & hoàn tất do nhân viên xác nhận thực tế).';
                    // Chế độ tự động: đợi đủ mốc cấu hình (mặc định 15 phút); khi Admin chủ động bấm duyệt ngay vẫn giữ tối thiểu ~55 giây kể từ lúc khách đặt để khách kịp hủy nếu đổi ý!
                    var graceTargetSec = state.ignoreDelay ? 55 : Math.max(55, delayMin * 60);
                    var remainForCustomer = Math.max(0, graceTargetSec - elapsedSec);
                    waitSeconds = Math.max(18, Math.min(graceTargetSec, remainForCustomer));
                    waitReason = 'Đợi khách kiểm tra / hủy đơn nếu cần (Chờ xác nhận) — Tự duyệt đơn #' + curOrderId + ' sau ';
                    inspectLabel = 'Kiểm tra danh sách sản phẩm, giá & khuyến mãi đơn #' + curOrderId + '...';
                }

                if (targetForm) {
                    var submitBtn = targetForm.querySelector('button[type="submit"]');
                    var detailCards = document.querySelectorAll('#adminOrderDetailLive .detail-card');
                    var productCard = detailCards[0] || null;
                    var infoCard = detailCards[detailCards.length - 1] || null;

                    // Trong lúc đợi khách (~55s ở trạng thái Chờ xác nhận), kiểm tra liên tục xem khách có bấm Hủy đơn không
                    var cancelWatchTimer = null;
                    var cancelledByCustomer = false;
                    function stopCancelWatch() {
                        if (cancelWatchTimer) {
                            clearInterval(cancelWatchTimer);
                            cancelWatchTimer = null;
                        }
                    }
                    function handleOrderCancelledMidWait() {
                        if (cancelledByCustomer) return;
                        cancelledByCustomer = true;
                        stopCancelWatch();
                        clearCountdown();
                        var curSt = readJson(ADMIN_FLOW_KEY);
                        if (curSt) {
                            var doneC = curSt.processedIds || [];
                            if (doneC.indexOf(curOrderId) === -1) doneC.push(curOrderId);
                            curSt.processedIds = doneC;
                            curSt.orderId = null;
                            curSt.startedAt = Date.now();
                            saveJson(ADMIN_FLOW_KEY, curSt);
                        }
                        showStatusBar('ℹ️ Khách vừa hủy đơn #' + curOrderId + ' — AI Agent dừng xác nhận & quay lại danh sách...');
                        if (window.fhToast) {
                            window.fhToast(
                                'Khách hàng đã chủ động hủy đơn #' + curOrderId + ' trong thời gian chờ. AI Agent đã dừng xác nhận đơn này!',
                                'info',
                                { title: '🛑 Đã dừng xác nhận đơn hủy' }
                            );
                        }
                        setTimeout(function () {
                            if (readJson(ADMIN_FLOW_KEY)) {
                                window.location.href = '/admin/orders';
                            }
                        }, 2600);
                    }
                    function checkOrderStillWaitingConfirm(cb) {
                        fetch('/admin/orders/live-signature?orderId=' + encodeURIComponent(curOrderId), {
                            headers: { 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
                            credentials: 'same-origin'
                        })
                        .then(function (r) { return r.ok ? r.json() : null; })
                        .then(function (sig) {
                            if (sig && sig.orderStatus && sig.orderStatus !== 'PENDING_CONFIRMATION') {
                                handleOrderCancelledMidWait();
                                if (typeof cb === 'function') cb(false);
                                return;
                            }
                            if (typeof cb === 'function') cb(true);
                        })
                        .catch(function () {
                            if (typeof cb === 'function') cb(true);
                        });
                    }
                    if (isConfirmStep) {
                        cancelWatchTimer = setInterval(function () {
                            if (!readJson(ADMIN_FLOW_KEY)) {
                                stopCancelWatch();
                                return;
                            }
                            checkOrderStillWaitingConfirm();
                        }, 3000);
                    }

                    // Đợi tự nhiên (gần 1 phút cho Chờ xác nhận, 22-25s cho các bước sau) có đếm ngược rõ ràng
                    waitWithCountdown(waitSeconds, function (s) {
                        return '🤖 Agent tự động: ' + waitReason + formatCountdownSec(s) + '...';
                    }, ADMIN_FLOW_KEY, function () {
                        stopCancelWatch();
                        if (cancelledByCustomer || !readJson(ADMIN_FLOW_KEY)) return;

                        function proceedClickStep() {
                            if (cancelledByCustomer || !readJson(ADMIN_FLOW_KEY)) return;
                            showStatusBar('🤖 Agent tự động (Đơn #' + curOrderId + '): ' + actionLabel + '...');
                            var steps = [];
                            if (productCard) {
                                steps.push({
                                    target: productCard,
                                    title: '🤖 Agent tự động',
                                    label: inspectLabel,
                                    click: false,
                                    holdMs: 2400
                                });
                            }
                            if (infoCard && infoCard !== productCard && isConfirmStep) {
                                steps.push({
                                    target: infoCard,
                                    title: '🤖 Agent tự động',
                                    label: 'Đối chiếu người nhận & địa chỉ giao hàng...',
                                    click: false,
                                    holdMs: 2200
                                });
                            }
                            steps.push({
                                target: submitBtn || targetForm,
                                title: '🤖 Agent tự động',
                                label: actionLabel,
                                click: true,
                                holdMs: 1700,
                                onArrive: function () {
                                    setTimeout(function () {
                                        if (cancelledByCustomer || !readJson(ADMIN_FLOW_KEY)) return;
                                        var noteInp = targetForm.querySelector('input[name="note"]');
                                        if (noteInp) noteInp.value = actionNote;
                                        var actorInp = targetForm.querySelector('input[name="agentActor"]');
                                        if (!actorInp) {
                                            actorInp = document.createElement('input');
                                            actorInp.type = 'hidden';
                                            actorInp.name = 'agentActor';
                                            targetForm.appendChild(actorInp);
                                        }
                                        actorInp.value = 'true';
                                        if (submitBtn) submitBtn.click();
                                        else targetForm.submit();
                                    }, 1150);
                                }
                            });
                            window.fhRunAgentCursor(steps);
                        }

                        if (isConfirmStep) {
                            checkOrderStillWaitingConfirm(function (stillWaiting) {
                                if (stillWaiting) proceedClickStep();
                            });
                        } else {
                            proceedClickStep();
                        }
                    });
                } else {
                    // Đơn này đã được duyệt sang Chờ xử lý (PENDING) -> DỪNG tại đây để Admin/Nhân viên đóng gói, bàn giao vận chuyển & hoàn tất thủ công theo thực tế!
                    var done = state.processedIds || [];
                    if (done.indexOf(curOrderId) === -1) done.push(curOrderId);
                    state.processedIds = done;
                    state.orderId = null;
                    state.startedAt = Date.now();
                    saveJson(ADMIN_FLOW_KEY, state);

                    waitWithCountdown(6, function (s) {
                        return '✓ AI Agent đã duyệt đơn #' + curOrderId + ' sang Chờ xử lý (giao hàng & hoàn tất do NV thao tác) — Về danh sách sau ' + s + 's...';
                    }, ADMIN_FLOW_KEY, function () {
                        var backLink = document.querySelector('a[href="/admin/orders"]');
                        window.fhRunAgentCursor([{
                            target: backLink || '#adminOrderDetailLive',
                            title: '🤖 Agent tự động',
                            label: 'Đã duyệt đơn #' + curOrderId + ' → Bàn giao nhân viên xử lý kho & giao vận',
                            click: true,
                            holdMs: 1300,
                            onArrive: function () {
                                setTimeout(function () {
                                    if (!readJson(ADMIN_FLOW_KEY)) return;
                                    window.location.href = '/admin/orders';
                                }, 900);
                            }
                        }]);
                    });
                }
            }
        }

        window.fhStartAdminOrderAgent = function (opts) {
            opts = opts || {};
            if (readJson(ADMIN_FLOW_KEY)) return; // Đang chạy rồi
            var ignoreDelay = !!opts.ignoreDelay;
            fetch('/admin/orders/agent-next-target?ignoreDelay=' + (ignoreDelay ? 'true' : 'false'), {
                headers: { 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
                credentials: 'same-origin'
            })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (data) {
                if (typeof opts.onDoneCheck === 'function') opts.onDoneCheck(data);
                if (!data || !data.found || !data.orderId) {
                    if (!opts.silentEmpty && window.fhToast) {
                        window.fhToast((data && data.message) ? data.message : 'Chưa có đơn hàng chờ nào cần AI Agent xử lý.', 'info');
                    }
                    return;
                }
                saveJson(ADMIN_FLOW_KEY, {
                    active: true,
                    ignoreDelay: ignoreDelay,
                    orderId: data.orderId,
                    processedIds: [],
                    startedAt: Date.now()
                });
                executeAdminStep();
            })
            .catch(function () {
                if (typeof opts.onDoneCheck === 'function') opts.onDoneCheck(null);
            });
        };

        // ------------------------------------------------------------------
        // B. LUỒNG KHÁCH HÀNG (TỪ CHAT AI): MỞ SP -> CHỌN BIẾN THỂ -> GIỎ HÀNG -> THANH TOÁN -> XÁC NHẬN ĐƠN
        // ------------------------------------------------------------------
        function findVariantClickTargets(plan) {
            var targets = [];
            var rawBtn = plan.variantId ? document.querySelector('#variantButtonsContainer button.variant-pill-btn[data-id="' + plan.variantId + '"]') : null;
            var matrixWrap = document.getElementById('shopeeVariantGroups');
            var matrixVisible = matrixWrap && matrixWrap.style.display !== 'none' && matrixWrap.children.length > 0;

            if (matrixVisible && rawBtn) {
                var wantSize = (rawBtn.getAttribute('data-size') || '').trim();
                var wantColor = (rawBtn.getAttribute('data-color') || '').trim();
                var pills = Array.prototype.slice.call(matrixWrap.querySelectorAll('button'));
                if (wantSize) {
                    var sizePill = pills.find(function (b) { return (b.textContent || '').trim() === wantSize && !b.disabled; });
                    if (sizePill) targets.push({ el: sizePill, label: 'Chọn phiên bản: ' + wantSize });
                }
                if (wantColor) {
                    var colorPill = pills.find(function (b) { return (b.textContent || '').trim().indexOf(wantColor) !== -1 && !b.disabled; });
                    if (colorPill) targets.push({ el: colorPill, label: 'Chọn màu sắc: ' + wantColor });
                }
            }
            if (!targets.length && rawBtn && !rawBtn.disabled) {
                targets.push({ el: rawBtn, label: 'Chọn biến thể: ' + (plan.variantName || rawBtn.getAttribute('data-name') || '') });
            }
            return targets;
        }

        function executeCustomerStep() {
            var state = readJson(CUST_FLOW_KEY);
            if (!state || !state.plan) return;
            var plan = state.plan;
            var path = window.location.pathname || '';

            // Bước 1: Mở trang sản phẩm, chọn biến thể, nhập số lượng, bấm Thêm vào giỏ hàng (thao tác từ từ tự nhiên)
            if (state.stage === 'PRODUCT') {
                var targetProductPath = '/products/' + plan.productId;
                if (path !== targetProductPath) {
                    showStatusBar('🤖 Agent tự động: Đang mở trang sản phẩm "' + (plan.productName || ('#' + plan.productId)) + '"...');
                    setTimeout(function () {
                        if (!readJson(CUST_FLOW_KEY)) return;
                        window.location.href = targetProductPath;
                    }, 1350);
                    return;
                }

                showStatusBar('🤖 Agent tự động: Bước 1/4 — Đang xem sản phẩm, chọn phiên bản & Thêm vào giỏ hàng...');
                setTimeout(function () {
                    if (!readJson(CUST_FLOW_KEY)) return;
                    var steps = [];
                    var varTargets = findVariantClickTargets(plan);
                    varTargets.forEach(function (vt) {
                        steps.push({
                            target: vt.el,
                            title: '🤖 Agent tự động',
                            label: vt.label,
                            click: true,
                            holdMs: 1700,
                            onArrive: function (el) {
                                if (el && !el.disabled) el.click();
                            }
                        });
                    });

                    var qtyInput = document.getElementById('quantity');
                    if (qtyInput) {
                        steps.push({
                            target: qtyInput,
                            title: '🤖 Agent tự động',
                            label: 'Nhập số lượng đặt mua: ' + (plan.quantity || 1) + ' chiếc',
                            click: true,
                            holdMs: 1600,
                            onArrive: function (el) {
                                if (el) {
                                    typeHumanLike(el, String(plan.quantity || 1), 180);
                                }
                            }
                        });
                    }

                    var addBtn = document.getElementById('addToCartBtn');
                    steps.push({
                        target: addBtn || '#addToCartForm',
                        title: '🤖 Agent tự động',
                        label: 'Bấm "THÊM VÀO GIỎ HÀNG"...',
                        click: true,
                        holdMs: 2400,
                        onArrive: function (el) {
                            if (el && el.click) el.click();
                        }
                    });

                    var cartHeaderBtn = document.querySelector('header a[href="/cart"]') || document.querySelector('a[href="/cart"]');
                    steps.push({
                        target: cartHeaderBtn || '#addToCartBtn',
                        title: '🤖 Agent tự động',
                        label: 'Di chuyển mở Giỏ hàng để tiến hành thanh toán...',
                        click: true,
                        holdMs: 1400,
                        onArrive: function () {
                            state.stage = 'CART';
                            state.startedAt = Date.now();
                            saveJson(CUST_FLOW_KEY, state);
                            setTimeout(function () {
                                if (!readJson(CUST_FLOW_KEY)) return;
                                window.location.href = '/cart';
                            }, 1150);
                        }
                    });

                    window.fhRunAgentCursor(steps);
                }, 1550);
                return;
            }

            // Bước 2: Trang Giỏ hàng (/cart) -> chọn đúng sản phẩm vừa thêm & bấm Tiến hành đặt hàng
            if (state.stage === 'CART' && path === '/cart') {
                showStatusBar('🤖 Agent tự động: Bước 2/4 — Kiểm tra Giỏ hàng & chọn sản phẩm đặt mua...');
                var checks = Array.prototype.slice.call(document.querySelectorAll('.fh-cart-item-check'));
                var exactKey = String(plan.productId) + (plan.variantId ? ('_' + plan.variantId) : '');
                var targetChk = checks.find(function (c) { return c.getAttribute('data-key') === exactKey; })
                    || checks.find(function (c) {
                        var k = c.getAttribute('data-key') || '';
                        return k === String(plan.productId) || k.indexOf(String(plan.productId) + '_') === 0;
                    })
                    || checks[0];

                var targetRow = targetChk ? targetChk.closest('tr') : null;
                var proceedBtn = document.getElementById('fhProceedCheckoutBtn');
                if (!proceedBtn) {
                    clearAllFlows();
                    return;
                }

                setTimeout(function () {
                    if (!readJson(CUST_FLOW_KEY)) return;
                    window.fhRunAgentCursor([
                        {
                            target: targetRow || '#fhSelectAllCart',
                            title: '🤖 Agent tự động',
                            label: 'Tích chọn đúng sản phẩm bạn muốn đặt mua',
                            click: true,
                            holdMs: 1850,
                            onArrive: function () {
                                if (targetChk) {
                                    checks.forEach(function (c) {
                                        var shouldCheck = (c === targetChk);
                                        if (c.checked !== shouldCheck) {
                                            c.checked = shouldCheck;
                                            c.dispatchEvent(new Event('change', { bubbles: true }));
                                        }
                                    });
                                }
                            }
                        },
                        {
                            target: proceedBtn,
                            title: '🤖 Agent tự động',
                            label: 'Bấm "TIẾN HÀNH ĐẶT HÀNG →"...',
                            click: true,
                            holdMs: 1500,
                            onArrive: function (el) {
                                state.stage = 'CHECKOUT';
                                state.startedAt = Date.now();
                                saveJson(CUST_FLOW_KEY, state);
                                setTimeout(function () {
                                    if (!readJson(CUST_FLOW_KEY)) return;
                                    if (el) el.click();
                                }, 1150);
                            }
                        }
                    ]);
                }, 1500);
                return;
            }

            // Bước 3: Trang Thanh toán (/orders/checkout) -> Điền địa chỉ, TỰ ĐỘNG TÌM & NHẬP VOUCHER TỐT NHẤT, chọn thanh toán & bấm Đặt hàng
            if (state.stage === 'CHECKOUT' && path === '/orders/checkout') {
                showStatusBar('🤖 Agent tự động: Bước 3/4 — Kiểm tra địa chỉ, tự động áp mã Voucher tốt nhất & thanh toán...');
                var addrCard = document.querySelector('.shopee-address-card') || document.querySelector('.address-detail-row');
                var openVoucherModalBtn = document.getElementById('btnOpenVoucherModal');
                var voucherManualInp = document.getElementById('voucherManualInput') || document.getElementById('voucherCode');
                var applyVoucherBtn = document.getElementById('btnApplyVoucher');
                var isVnPay = (plan.paymentMethod || '').toUpperCase() === 'VNPAY';
                var payCard = document.getElementById(isVnPay ? 'optCardVnPay' : 'optCardCash');
                var submitBtn = document.querySelector('.btn-shopee-checkout');

                if (!submitBtn) {
                    clearAllFlows();
                    return;
                }

                // Chủ động kiểm tra mã Voucher giảm sâu nhất hiện có cho đơn hàng này
                fetch('/orders/voucher/best', {
                    headers: { 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
                    credentials: 'same-origin'
                })
                .then(function (r) { return r.ok ? r.json() : null; })
                .catch(function () { return null; })
                .then(function (bestVoucher) {
                    if (!readJson(CUST_FLOW_KEY)) return;

                    setTimeout(function () {
                        if (!readJson(CUST_FLOW_KEY)) return;
                        var steps = [
                            {
                                target: addrCard || submitBtn,
                                title: '🤖 Agent tự động',
                                label: 'Kiểm tra & áp dụng địa chỉ giao: ' + (plan.address || ''),
                                click: true,
                                holdMs: 1900,
                                onArrive: function () {
                                    var addrInp = document.getElementById('shippingAddressInput');
                                    if (addrInp && plan.fullShippingAddress) {
                                        addrInp.value = plan.fullShippingAddress;
                                    }
                                    var recEl = document.getElementById('displayRecipient') || document.getElementById('displayRecipientText');
                                    if (recEl && plan.customerName) {
                                        recEl.textContent = plan.customerName + (plan.phone ? (' ' + plan.phone) : '');
                                    }
                                    var detEl = document.getElementById('displayDetail') || document.getElementById('displayAddressDetail');
                                    if (detEl && plan.address) {
                                        detEl.textContent = plan.address;
                                    } else if (!detEl && addrCard && plan.fullShippingAddress) {
                                        var row = addrCard.querySelector('.address-detail-row');
                                        if (row) {
                                            row.innerHTML = '<div style="font-weight:800;color:#111827;font-size:13.5px;">📍 ' + plan.fullShippingAddress.replace(/</g, '&lt;') + '</div>';
                                        }
                                    }
                                }
                            }
                        ];

                        // Nếu có mã Voucher hợp lệ -> Mở hộp chọn Voucher kiểu Shopee, chọn đúng mã tốt nhất & bấm Đồng Ý!
                        if (bestVoucher && bestVoucher.found && bestVoucher.code && openVoucherModalBtn) {
                            var vCode = String(bestVoucher.code).trim().toUpperCase();
                            var discLabel = bestVoucher.discount
                                ? (' (giảm ' + Math.round(Number(bestVoucher.discount)).toLocaleString('vi-VN') + ' ₫)')
                                : '';
                            steps.push({
                                target: openVoucherModalBtn,
                                title: '🤖 Agent tự động',
                                label: '🎟 Bấm "Áp dụng Voucher" để chọn ưu đãi tốt nhất của shop...',
                                click: true,
                                holdMs: 1850,
                                onArrive: function (el) {
                                    if (el && el.click) el.click();
                                }
                            });
                            steps.push({
                                target: function () {
                                    return document.querySelector('.shopee-v-card[data-voucher-code="' + vCode + '"][data-eligible="true"]')
                                        || voucherManualInp
                                        || openVoucherModalBtn;
                                },
                                title: '🤖 Agent tự động',
                                label: 'Chọn Voucher tốt nhất: ' + vCode + discLabel,
                                click: true,
                                holdMs: Math.max(1900, vCode.length * 140 + 900),
                                onArrive: function (el) {
                                    if (el && el.classList && el.classList.contains('shopee-v-card')) {
                                        el.click();
                                    } else if (voucherManualInp) {
                                        typeHumanLike(voucherManualInp, vCode, 145);
                                    }
                                }
                            });
                            steps.push({
                                target: function () {
                                    return document.getElementById('btnConfirmVoucherModal') || applyVoucherBtn || openVoucherModalBtn;
                                },
                                title: '🤖 Agent tự động',
                                label: 'Bấm "Đồng Ý" áp dụng mã ' + vCode + ' để trừ tiền trực tiếp...',
                                click: true,
                                holdMs: 2400,
                                onArrive: function (el) {
                                    if (el && el.click) el.click();
                                }
                            });
                        } else if (bestVoucher && bestVoucher.found && bestVoucher.code && voucherManualInp && applyVoucherBtn) {
                            var vCodeLegacy = String(bestVoucher.code).trim();
                            var discLabelLegacy = bestVoucher.discount
                                ? (' (giảm ' + Math.round(Number(bestVoucher.discount)).toLocaleString('vi-VN') + ' ₫)')
                                : '';
                            steps.push({
                                target: voucherManualInp,
                                title: '🤖 Agent tự động',
                                label: '🎟 Tự động nhập mã Voucher tốt nhất: ' + vCodeLegacy + discLabelLegacy,
                                click: true,
                                holdMs: Math.max(1900, vCodeLegacy.length * 175 + 950),
                                onArrive: function (el) {
                                    typeHumanLike(el, vCodeLegacy, 165);
                                }
                            });
                            steps.push({
                                target: applyVoucherBtn,
                                title: '🤖 Agent tự động',
                                label: 'Bấm "Áp Dụng" mã ' + vCodeLegacy + ' để trừ tiền trực tiếp...',
                                click: true,
                                holdMs: 2500,
                                onArrive: function (el) {
                                    if (el && el.click) el.click();
                                }
                            });
                        } else if (openVoucherModalBtn || voucherManualInp) {
                            steps.push({
                                target: openVoucherModalBtn || voucherManualInp,
                                title: '🤖 Agent tự động',
                                label: 'Đã kiểm tra kho Voucher (chưa có mã đủ điều kiện cho đơn này)',
                                click: false,
                                holdMs: 1400
                            });
                        }

                        steps.push({
                            target: payCard || submitBtn,
                            title: '🤖 Agent tự động',
                            label: isVnPay ? 'Chọn thanh toán Online VNPay / VietQR' : 'Chọn thanh toán khi nhận hàng (COD)',
                            click: true,
                            holdMs: 1850,
                            onArrive: function () {
                                if (typeof window.updatePaymentSelect === 'function') {
                                    window.updatePaymentSelect(isVnPay ? 'VNPAY' : 'CASH');
                                } else if (payCard) {
                                    payCard.click();
                                }
                            }
                        });

                        steps.push({
                            target: submitBtn,
                            title: '🤖 Agent tự động',
                            label: 'Bấm "ĐẶT HÀNG NGAY"...',
                            click: true,
                            holdMs: 1550,
                            onArrive: function (el) {
                                state.stage = isVnPay ? 'DONE' : 'CONFIRM';
                                state.startedAt = Date.now();
                                saveJson(CUST_FLOW_KEY, state);
                                setTimeout(function () {
                                    if (!readJson(CUST_FLOW_KEY)) return;
                                    if (el) el.click();
                                }, 1200);
                            }
                        });

                        window.fhRunAgentCursor(steps);
                    }, 1500);
                });
                return;
            }

            // Bước 4: Trang Xác nhận hoàn tất COD (/orders/confirm/{id}) -> bấm Xác nhận hoàn tất đặt hàng
            if (state.stage === 'CONFIRM' && /^\/orders\/confirm\/\d+$/.test(path)) {
                showStatusBar('🤖 Agent tự động: Bước 4/4 — Đối chiếu thông tin & Xác nhận hoàn tất đơn hàng...');
                var infoBox = document.querySelector('.confirm-info-box');
                var completeBtn = document.querySelector('#fhCompleteConfirmForm button.btn-complete-cod');
                if (!completeBtn) {
                    clearAllFlows();
                    return;
                }
                setTimeout(function () {
                    if (!readJson(CUST_FLOW_KEY)) return;
                    window.fhRunAgentCursor([
                        {
                            target: infoBox || completeBtn,
                            title: '🤖 Agent tự động',
                            label: 'Đối chiếu lại sản phẩm, mã giảm giá, tổng tiền & địa chỉ giao...',
                            click: false,
                            holdMs: 2400
                        },
                        {
                            target: completeBtn,
                            title: '🤖 Agent tự động',
                            label: 'Bấm "✓ Xác nhận hoàn tất đặt hàng"...',
                            click: true,
                            holdMs: 1600,
                            onArrive: function (el) {
                                state.stage = 'DONE';
                                state.startedAt = Date.now();
                                saveJson(CUST_FLOW_KEY, state);
                                setTimeout(function () {
                                    if (!readJson(CUST_FLOW_KEY)) return;
                                    if (el) el.click();
                                }, 1150);
                            }
                        }
                    ]);
                }, 1600);
                return;
            }

            // Hoàn tất trên trang chi tiết đơn hàng /orders/{id}
            var ordMatch = path.match(/^\/orders\/(\d+)$/);
            if (ordMatch) {
                var finishedOrderId = parseInt(ordMatch[1], 10);
                clearAllFlows();
                var params = new URLSearchParams();
                params.append('orderId', String(finishedOrderId));
                var csrf = getCsrfParam();
                if (csrf) params.append('_csrf', csrf);
                fetch('/support/chat/agent-order-done', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
                    credentials: 'same-origin',
                    body: params
                }).catch(function () {});

                if (window.fhToast) {
                    window.fhToast(
                        'AI Agent đã đặt xong đơn hàng #' + finishedOrderId + ' (tự động áp dụng Voucher tốt nhất nếu có). Đơn đang Chờ xác nhận — bạn có gần 1 phút nếu muốn hủy đơn!',
                        'success',
                        { title: '🎉 AI Agent đã đặt hàng thành công!', duration: 10000 }
                    );
                }
            }
        }

        window.fhStartCustomerOrderAgent = function (plan) {
            if (!plan || !plan.productId) return;
            saveJson(CUST_FLOW_KEY, {
                active: true,
                stage: 'PRODUCT',
                plan: plan,
                startedAt: Date.now()
            });
            executeCustomerStep();
        };

        window.fhStopAgentWorkflow = clearAllFlows;

        document.addEventListener('DOMContentLoaded', function () {
            if (readJson(ADMIN_FLOW_KEY)) {
                setTimeout(executeAdminStep, 450);
            } else if (readJson(CUST_FLOW_KEY)) {
                setTimeout(executeCustomerStep, 450);
            }
        });
    })();

    // ======================================================================
    // 10. HỘP THOẠI XÁC NHẬN ĐĂNG XUẤT TOÀN HỆ THỐNG (KHÁCH HÀNG & ADMIN/STAFF)
    //     Chặn mọi form /auth/logout và hỏi xác nhận rõ ràng: "Đăng xuất" hoặc "Ở lại".
    // ======================================================================
    (function initLogoutConfirmationModal() {
        var pendingLogoutForm = null;

        function ensureModal() {
            var existing = document.getElementById('fhLogoutConfirmModal');
            if (existing) return existing;

            var wrap = document.createElement('div');
            wrap.id = 'fhLogoutConfirmModal';
            wrap.className = 'fh-logout-backdrop';
            wrap.setAttribute('role', 'dialog');
            wrap.setAttribute('aria-modal', 'true');
            wrap.setAttribute('aria-labelledby', 'fhLogoutModalTitle');
            wrap.innerHTML =
                '<div class="fh-logout-card">' +
                '  <div class="fh-logout-icon">🚪</div>' +
                '  <h3 id="fhLogoutModalTitle" class="fh-logout-title">Xác nhận đăng xuất</h3>' +
                '  <p class="fh-logout-desc">Bạn có chắc chắn muốn đăng xuất khỏi tài khoản FlareHub hiện tại không?</p>' +
                '  <div class="fh-logout-actions">' +
                '    <button type="button" id="fhLogoutCancelBtn" class="fh-logout-btn-cancel">Ở lại</button>' +
                '    <button type="button" id="fhLogoutConfirmBtn" class="fh-logout-btn-ok">Đăng xuất ngay</button>' +
                '  </div>' +
                '</div>';
            document.body.appendChild(wrap);

            wrap.addEventListener('click', function (ev) {
                if (ev.target === wrap) closeModal();
            });
            document.getElementById('fhLogoutCancelBtn').addEventListener('click', closeModal);
            document.getElementById('fhLogoutConfirmBtn').addEventListener('click', function () {
                var f = pendingLogoutForm;
                closeModal();
                if (f) {
                    f.setAttribute('data-fh-logout-confirmed', '1');
                    HTMLFormElement.prototype.submit.call(f);
                }
            });
            document.addEventListener('keydown', function (ev) {
                if (ev.key === 'Escape' && wrap.style.display === 'flex') {
                    closeModal();
                }
            });
            return wrap;
        }

        function closeModal() {
            pendingLogoutForm = null;
            var m = document.getElementById('fhLogoutConfirmModal');
            if (m) m.style.display = 'none';
        }

        document.addEventListener('submit', function (ev) {
            var form = ev.target;
            if (!form || form.tagName !== 'FORM') return;
            var action = form.getAttribute('action') || '';
            if (action.indexOf('/auth/logout') === -1) return;
            if (form.getAttribute('data-fh-logout-confirmed') === '1') return;

            ev.preventDefault();
            ev.stopPropagation();
            pendingLogoutForm = form;
            var modal = ensureModal();
            modal.style.display = 'flex';
            var cancelBtn = document.getElementById('fhLogoutCancelBtn');
            if (cancelBtn) setTimeout(function () { cancelBtn.focus(); }, 40);
        }, true);
    })();
})();
