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
})();
