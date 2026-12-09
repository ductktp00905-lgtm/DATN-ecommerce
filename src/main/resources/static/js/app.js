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

    window.fhToast = function (message, type) {
        if (!message) return;
        var kind = type === 'error' ? 'error' : (type === 'info' ? 'info' : 'success');
        var iconChar = kind === 'error' ? '!' : (kind === 'info' ? 'i' : '✓');
        var container = getToastContainer();

        var toast = document.createElement('div');
        toast.className = 'fh-toast fh-toast--' + kind;
        toast.innerHTML =
            '<span class="fh-toast-icon">' + iconChar + '</span>' +
            '<div class="fh-toast-body"></div>' +
            '<button type="button" class="fh-toast-close" aria-label="Đóng">&times;</button>';
        toast.querySelector('.fh-toast-body').textContent = message;

        var removeToast = function () {
            if (toast.classList.contains('fh-toast-hide')) return;
            toast.classList.remove('fh-toast-show');
            toast.classList.add('fh-toast-hide');
            setTimeout(function () {
                if (toast.parentNode) toast.parentNode.removeChild(toast);
            }, 320);
        };

        toast.querySelector('.fh-toast-close').addEventListener('click', removeToast);
        container.appendChild(toast);

        requestAnimationFrame(function () {
            requestAnimationFrame(function () {
                toast.classList.add('fh-toast-show');
            });
        });

        setTimeout(removeToast, 3600);
    };

    // ======================================================================
    // 2. MODAL XÁC NHẬN CÓ ANIMATION (200-300ms)
    // ======================================================================
    window.fhConfirm = function (message, onConfirm) {
        var backdrop = document.createElement('div');
        backdrop.className = 'fh-modal-backdrop';
        backdrop.innerHTML =
            '<div class="fh-modal-dialog" role="dialog" aria-modal="true">' +
            '  <div class="fh-modal-title"><svg class="fh-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg> Xác nhận thao tác</div>' +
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
                            submitBtn.innerHTML = '<span>Đang xử lý...</span>';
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
                            submitBtn.innerHTML = '<span>Đang xử lý...</span>';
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
})();
