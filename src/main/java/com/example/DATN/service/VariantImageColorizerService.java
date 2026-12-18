package com.example.DATN.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Locale;

/**
 * Tự động tạo ảnh biến thể màu sắc chuẩn studio (.jpg) từ ảnh gốc của sản phẩm và mã màu (colorHex)
 * mà Admin chọn khi thêm/sửa biến thể.
 *
 * Dùng thuật toán tách nền studio theo biên (border-seeded edge-aware flood fill) để CHỈ đổi màu
 * phần thân sản phẩm, giữ nguyên 100% nền trắng/xám studio và bóng đổ tự nhiên bên ngoài.
 */
@Service
public class VariantImageColorizerService {

    private static final Path UPLOAD_PRODUCTS_DIR = Paths.get("uploads", "products");
    public static final String GENERATED_PREFIX_V2 = "/uploads/products/var2-p";
    public static final String LEGACY_GENERATED_PREFIX_V1 = "/uploads/products/var-p";

    /**
     * Sinh (hoặc tái sử dụng từ bộ nhớ đệm trên đĩa) ảnh studio đã chuyển màu cho biến thể.
     */
    public String generateTintedVariantImage(String baseImageUrl, Integer productId, String colorHex, String colorLabel) {
        if (baseImageUrl == null || baseImageUrl.isBlank() || colorHex == null || colorHex.isBlank()) {
            return baseImageUrl;
        }
        Color tint = parseHexColor(colorHex);
        if (tint == null) {
            return baseImageUrl;
        }

        try {
            String safeHex = normalizeHex(colorHex);
            if (safeHex == null) {
                return baseImageUrl;
            }
            String baseName = extractBaseStem(baseImageUrl);
            String pid = (productId != null) ? String.valueOf(productId) : "0";
            String outName = "var2-p" + pid + "-" + baseName + "-" + safeHex + ".jpg";

            Files.createDirectories(UPLOAD_PRODUCTS_DIR);
            Path outPath = UPLOAD_PRODUCTS_DIR.resolve(outName);
            if (Files.exists(outPath) && Files.size(outPath) > 1024) {
                return "/uploads/products/" + outName;
            }

            BufferedImage src = loadSourceImage(baseImageUrl);
            if (src == null) {
                return baseImageUrl;
            }

            BufferedImage tinted = applyProductOnlyStudioTint(src, tint);
            writeJpg(tinted, outPath.toFile());
            return "/uploads/products/" + outName;
        } catch (Exception ex) {
            return baseImageUrl;
        }
    }

    /**
     * Kiểm tra biến thể có cần tự động chuyển màu hay không.
     */
    public boolean isDistinctColor(String variantHex, String variantColor, String defaultHex, String defaultColor) {
        String vh = normalizeHex(variantHex);
        String dh = normalizeHex(defaultHex);
        String vc = normalizeText(variantColor);
        String dc = normalizeText(defaultColor);

        if (vh == null) {
            return false;
        }
        if (dh != null && !vh.equals(dh)) {
            return true;
        }
        return !vc.isEmpty() && !dc.isEmpty() && !vc.equals(dc);
    }

    /**
     * Trả về true nếu ảnh biến thể cũ được sinh bởi thuật toán v1 (bị lem nền) để hệ thống tự nâng cấp sang v2.
     */
    public boolean isLegacyV1Generated(String imageUrl) {
        return imageUrl != null && imageUrl.startsWith(LEGACY_GENERATED_PREFIX_V1);
    }

    private BufferedImage loadSourceImage(String imageUrl) throws Exception {
        String clean = imageUrl.trim();
        if (clean.startsWith("/")) {
            clean = clean.substring(1);
        }
        Path diskPath = Paths.get(clean);
        if (Files.exists(diskPath) && Files.isRegularFile(diskPath)) {
            return ImageIO.read(diskPath.toFile());
        }
        ClassPathResource res = new ClassPathResource("static/" + clean);
        if (res.exists()) {
            try (InputStream is = res.getInputStream()) {
                return ImageIO.read(is);
            }
        }
        return null;
    }

    /**
     * Tách nền studio bằng flood-fill nhận diện cạnh từ 4 viền ảnh + làm mịn biên,
     * sau đó CHỈ pha màu lên phần thân sản phẩm (không chạm vào nền studio).
     */
    private BufferedImage applyProductOnlyStudioTint(BufferedImage src, Color tint) {
        int w = src.getWidth();
        int h = src.getHeight();
        int total = w * h;

        int[] pixels = new int[total];
        src.getRGB(0, 0, w, h, pixels, 0, w);

        float[] lum = new float[total];
        float[] sat = new float[total];
        for (int i = 0; i < total; i++) {
            int rgb = pixels[i];
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            lum[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
            int maxC = Math.max(r, Math.max(g, b));
            int minC = Math.min(r, Math.min(g, b));
            sat[i] = maxC == 0 ? 0f : (float) (maxC - minC) / maxC;
        }

        // 1. Tính độ lớn gradient (biên cạnh) tại từng điểm ảnh bằng toán tử Sobel nhanh trên độ sáng
        float[] grad = new float[total];
        for (int y = 1; y < h - 1; y++) {
            int row = y * w;
            for (int x = 1; x < w - 1; x++) {
                float gx = -lum[row - w + x - 1] + lum[row - w + x + 1]
                        - 2f * lum[row + x - 1] + 2f * lum[row + x + 1]
                        - lum[row + w + x - 1] + lum[row + w + x + 1];
                float gy = -lum[row - w + x - 1] - 2f * lum[row - w + x] - lum[row - w + x + 1]
                        + lum[row + w + x - 1] + 2f * lum[row + w + x] + lum[row + w + x + 1];
                grad[row + x] = (float) Math.sqrt(gx * gx + gy * gy);
            }
        }

        // 2. Ước lượng độ sáng trung bình viền nền studio để không tràn vào sản phẩm tối/trung tính
        float borderSum = 0f;
        int borderCnt = 0;
        for (int x = 0; x < w; x++) {
            borderSum += lum[x] + lum[(h - 1) * w + x];
            borderCnt += 2;
        }
        for (int y = 1; y < h - 1; y++) {
            borderSum += lum[y * w] + lum[y * w + (w - 1)];
            borderCnt += 2;
        }
        float avgBorderLum = borderSum / Math.max(1, borderCnt);
        float minBgLum = Math.max(0.55f, avgBorderLum - 0.24f);

        // 3. Border-seeded BFS flood-fill sắc nét (không giãn barrier để không tạo viền lem ngoài cạnh máy)
        boolean[] isBg = new boolean[total];
        ArrayDeque<Integer> queue = new ArrayDeque<>(w * 4);

        for (int x = 0; x < w; x++) {
            enqueueBg(x, 0, w, isBg, queue);
            enqueueBg(x, h - 1, w, isBg, queue);
        }
        for (int y = 1; y < h - 1; y++) {
            enqueueBg(0, y, w, isBg, queue);
            enqueueBg(w - 1, y, w, isBg, queue);
        }

        int[] dx = {-1, 1, 0, 0};
        int[] dy = {0, 0, -1, 1};
        while (!queue.isEmpty()) {
            int idx = queue.poll();
            int cx = idx % w;
            int cy = idx / w;
            float cLum = lum[idx];
            int cRgb = pixels[idx];
            int cr = (cRgb >> 16) & 0xFF;
            int cg = (cRgb >> 8) & 0xFF;
            int cb = cRgb & 0xFF;

            for (int d = 0; d < 4; d++) {
                int nx = cx + dx[d];
                int ny = cy + dy[d];
                if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
                int nIdx = ny * w + nx;
                if (isBg[nIdx]) continue;

                if (sat[nIdx] > 0.14f) continue;
                if (lum[nIdx] < minBgLum) continue;
                if (grad[nIdx] > 0.105f) continue;

                int nRgb = pixels[nIdx];
                int nr = (nRgb >> 16) & 0xFF;
                int ng = (nRgb >> 8) & 0xFF;
                int nb = nRgb & 0xFF;
                int diff = Math.abs(cr - nr) + Math.abs(cg - ng) + Math.abs(cb - nb);
                if (diff > 22) continue;
                if (Math.abs(cLum - lum[nIdx]) > 0.042f) continue;

                isBg[nIdx] = true;
                queue.add(nIdx);
            }
        }

        // 3b. Lấp kín 100% phần thân nằm gọn bên trong đường bao sản phẩm (xử lý hoàn hảo máy vỏ trắng trên nền trắng)
        int[] minX = new int[h];
        int[] maxX = new int[h];
        int[] minY = new int[w];
        int[] maxY = new int[w];
        java.util.Arrays.fill(minX, w);
        java.util.Arrays.fill(maxX, -1);
        java.util.Arrays.fill(minY, h);
        java.util.Arrays.fill(maxY, -1);

        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                if (!isBg[row + x]) {
                    if (x < minX[y]) minX[y] = x;
                    if (x > maxX[y]) maxX[y] = x;
                    if (y < minY[x]) minY[x] = y;
                    if (y > maxY[x]) maxY[x] = y;
                }
            }
        }
        for (int y = 1; y < h - 1; y++) {
            if (minX[y] >= maxX[y]) continue;
            int row = y * w;
            for (int x = minX[y] + 1; x < maxX[y]; x++) {
                if (isBg[row + x] && y > minY[x] && y < maxY[x]) {
                    isBg[row + x] = false;
                }
            }
        }

        // 4. Mở rộng nền 1px trên điểm nền sáng sát biên để đường cắt ôm sát thân máy (không viền lem)
        boolean[] bgDilated = isBg.clone();
        for (int y = 1; y < h - 1; y++) {
            int row = y * w;
            for (int x = 1; x < w - 1; x++) {
                int idx = row + x;
                if (!isBg[idx] && lum[idx] > minBgLum && sat[idx] < 0.10f && grad[idx] < 0.14f) {
                    if (isBg[idx - 1] || isBg[idx + 1] || isBg[idx - w] || isBg[idx + w]) {
                        bgDilated[idx] = true;
                    }
                }
            }
        }

        // Mặt nạ tiền cảnh (1.0 = sản phẩm, 0.0 = nền studio) với làm mịn bán kính 1px sắc nét
        float[] fgRaw = new float[total];
        for (int i = 0; i < total; i++) {
            fgRaw[i] = bgDilated[i] ? 0.0f : 1.0f;
        }
        float[] fgMask = boxBlurMask(fgRaw, w, h, 1);

        // 5. Pha màu chân thực CHỈ lên phần thân sản phẩm (giữ nguyên bóng đổ, kính đen & nền studio)
        float[] tintHsb = Color.RGBtoHSB(tint.getRed(), tint.getGreen(), tint.getBlue(), null);
        float tintSat = tintHsb[1];
        float tintBri = tintHsb[2];

        float baseStrength = tintSat > 0.35f ? 0.56f : (tintBri < 0.25f ? 0.54f : 0.44f);
        float lumAdjust = tintBri < 0.28f ? 0.72f : (tintBri > 0.88f && tintSat < 0.12f ? 1.14f : 1.0f);

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] outPixels = new int[total];

        for (int i = 0; i < total; i++) {
            float m = fgMask[i];
            int rgb = pixels[i];
            if (m <= 0.005f) {
                outPixels[i] = rgb;
                continue;
            }

            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            float l = lum[i];

            // Giảm lực nhuộm trên phần mặt kính/màn hình cực tối (l < 0.14) để kính & màn hình LED vẫn tự nhiên
            float glassAtten = l < 0.14f ? (0.35f + (l / 0.14f) * 0.65f) : 1.0f;
            // Giữ bóng đổ mờ dưới sàn gần cạnh dưới không bị nhuộm rực
            float shadowAtten = 1.0f;
            int y = i / w;
            if (y > h * 0.86f && l > 0.58f && sat[i] < 0.08f) {
                shadowAtten = Math.max(0f, (0.80f - l) / 0.22f);
            }

            float k = baseStrength * m * glassAtten * shadowAtten;
            if (k <= 0.005f) {
                outPixels[i] = rgb;
                continue;
            }

            float effLum = Math.max(0.08f, Math.min(1.06f, l * (1.0f + (lumAdjust - 1.0f) * m)));
            float tr = tint.getRed() * (0.32f + 0.80f * effLum);
            float tg = tint.getGreen() * (0.32f + 0.80f * effLum);
            float tb = tint.getBlue() * (0.32f + 0.80f * effLum);

            int nr = clamp((int) (r * (1f - k) + tr * k));
            int ng = clamp((int) (g * (1f - k) + tg * k));
            int nb = clamp((int) (b * (1f - k) + tb * k));
            outPixels[i] = (nr << 16) | (ng << 8) | nb;
        }

        out.setRGB(0, 0, w, h, outPixels, 0, w);
        return out;
    }

    private void enqueueBg(int x, int y, int w, boolean[] isBg, ArrayDeque<Integer> queue) {
        int idx = y * w + x;
        if (!isBg[idx]) {
            isBg[idx] = true;
            queue.add(idx);
        }
    }

    private float[] boxBlurMask(float[] src, int w, int h, int radius) {
        float[] tmp = new float[w * h];
        float[] dst = new float[w * h];
        int diam = radius * 2 + 1;
        // Horizontal pass
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                float sum = 0f;
                for (int k = -radius; k <= radius; k++) {
                    int sx = Math.max(0, Math.min(w - 1, x + k));
                    sum += src[row + sx];
                }
                tmp[row + x] = sum / diam;
            }
        }
        // Vertical pass
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                float sum = 0f;
                for (int k = -radius; k <= radius; k++) {
                    int sy = Math.max(0, Math.min(h - 1, y + k));
                    sum += tmp[sy * w + x];
                }
                dst[row + x] = sum / diam;
            }
        }
        return dst;
    }

    private void writeJpg(BufferedImage img, File out) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        ImageWriter writer = writers.next();
        try (FileImageOutputStream fios = new FileImageOutputStream(out)) {
            writer.setOutput(fios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.92f);
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
    }

    private Color parseHexColor(String raw) {
        String hex = normalizeHex(raw);
        if (hex == null) return null;
        try {
            return Color.decode("#" + hex);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String normalizeHex(String raw) {
        if (raw == null) return null;
        String clean = raw.trim().replace("#", "").toLowerCase(Locale.ROOT);
        if (clean.length() == 3) {
            clean = "" + clean.charAt(0) + clean.charAt(0)
                    + clean.charAt(1) + clean.charAt(1)
                    + clean.charAt(2) + clean.charAt(2);
        }
        return clean.matches("[0-9a-f]{6}") ? clean : null;
    }

    private String normalizeText(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    private String extractBaseStem(String url) {
        String fn = url.substring(url.lastIndexOf('/') + 1);
        int dot = fn.lastIndexOf('.');
        String stem = dot > 0 ? fn.substring(0, dot) : fn;
        stem = stem.replaceAll("[^a-zA-Z0-9-]", "");
        return stem.length() > 28 ? stem.substring(0, 28) : stem;
    }

    private int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
