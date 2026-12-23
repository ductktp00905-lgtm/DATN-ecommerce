/**
 * FlareHub — Client Helper Script (Vanilla JavaScript)
 * Đảm bảo tương thích mọi trình duyệt, không phụ thuộc thư viện ngoài.
 */
(function () {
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
            el.style.transition = 'transform 680ms cubic-bezier(0.22,1,0.36,1),opacity 240ms ease';
            el.classList.add('visible');

            var idx = 0;
            function nextStep() {
                if (idx >= steps.length) {
                    hideTimer = setTimeout(function () {
                        el.classList.remove('visible');
                        if (typeof onComplete === 'function') onComplete();
                    }, 750);
                    return;
                }
                var st = steps[idx++];
                var pos = resolveCoords(st.target);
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
                            }, 900);
                        }
                        setTimeout(function () { el.classList.remove('clicking'); }, 200);
                    }
                    if (typeof st.onArrive === 'function') {
                        try { st.onArrive(pos.el); } catch (e) {}
                    }
                    setTimeout(nextStep, st.holdMs || 650);
                }, 700);
            }
            requestAnimationFrame(nextStep);
        };
    })();
})();
