package com.example.DATN.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Iterator;
import java.util.Locale;

/**
 * Tự động tạo ảnh biến thể màu sắc chuẩn studio (.jpg) từ ảnh gốc của sản phẩm và mã màu (colorHex)
 * mà Admin chọn khi thêm/sửa biến thể, giữ nguyên nền sáng studio & bóng đổ chân thực.
 */
@Service
public class VariantImageColorizerService {

    private static final Path UPLOAD_PRODUCTS_DIR = Paths.get("uploads", "products");

    /**
     * Sinh (hoặc tái sử dụng từ bộ nhớ đệm trên đĩa) ảnh studio đã chuyển màu cho biến thể.
     *
     * @param baseImageUrl ảnh gốc của sản phẩm (vd: /uploads/products/fridge-lg-sidebyside.jpg)
     * @param productId    ID sản phẩm
     * @param colorHex     mã màu hex do Admin chọn (vd: #ec4899)
     * @param colorLabel   tên màu hiển thị ở góc ảnh (vd: Hồng)
     * @return URL ảnh biến thể mới (/uploads/products/var-...) hoặc baseImageUrl nếu không thể xử lý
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
            String safeHex = colorHex.trim().replace("#", "").toLowerCase(Locale.ROOT).replaceAll("[^0-9a-f]", "");
            if (safeHex.length() < 3) {
                return baseImageUrl;
            }
            String baseName = extractBaseStem(baseImageUrl);
            String labelHash = Integer.toHexString((colorLabel != null ? colorLabel.trim() : "").hashCode());
            String pid = (productId != null) ? String.valueOf(productId) : "0";
            String outName = "var-p" + pid + "-" + baseName + "-" + safeHex + "-" + labelHash + ".jpg";

            Files.createDirectories(UPLOAD_PRODUCTS_DIR);
            Path outPath = UPLOAD_PRODUCTS_DIR.resolve(outName);
            if (Files.exists(outPath) && Files.size(outPath) > 1024) {
                return "/uploads/products/" + outName;
            }

            BufferedImage src = loadSourceImage(baseImageUrl);
            if (src == null) {
                return baseImageUrl;
            }

            BufferedImage tinted = applyStudioTint(src, tint, colorLabel);
            writeJpg(tinted, outPath.toFile());
            return "/uploads/products/" + outName;
        } catch (Exception ex) {
            return baseImageUrl;
        }
    }

    /**
     * Kiểm tra biến thể có cần tự động chuyển màu hay không:
     * cần khi màu của biến thể khác với màu biến thể mặc định (hoặc màu sản phẩm gốc).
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

    private BufferedImage loadSourceImage(String imageUrl) throws Exception {
        String clean = imageUrl.trim();
        if (clean.startsWith("/")) {
            clean = clean.substring(1);
        }
        // 1. Thử đọc từ thư mục uploads/ ngoài đĩa
        Path diskPath = Paths.get(clean);
        if (Files.exists(diskPath) && Files.isRegularFile(diskPath)) {
            return ImageIO.read(diskPath.toFile());
        }
        // 2. Thử đọc từ classpath static/
        ClassPathResource res = new ClassPathResource("static/" + clean);
        if (res.exists()) {
            try (InputStream is = res.getInputStream()) {
                return ImageIO.read(is);
            }
        }
        return null;
    }

    private BufferedImage applyStudioTint(BufferedImage src, Color tint, String label) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

        // Tính độ sáng & độ bão hòa của màu đích để điều chỉnh lực pha màu tự nhiên
        float[] tintHsb = Color.RGBtoHSB(tint.getRed(), tint.getGreen(), tint.getBlue(), null);
        float tintSat = tintHsb[1];
        float tintBri = tintHsb[2];

        // Màu đậm/tươi cần độ phủ rõ hơn để khách nhìn thấy chuyển màu rõ rệt ngay lập tức
        float strength = tintSat > 0.35f ? 0.54f : (tintBri < 0.28f ? 0.56f : 0.42f);
        float lumAdjust = tintBri < 0.28f ? 0.72f : (tintBri > 0.88f && tintSat < 0.12f ? 1.12f : 1.0f);

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;

                float lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
                int maxC = Math.max(r, Math.max(g, b));
                int minC = Math.min(r, Math.min(g, b));
                float sat = maxC == 0 ? 0f : (float) (maxC - minC) / maxC;

                // Bảo toàn nền studio sáng mượt mà (smoothstep, không tạo viền răng cưa)
                float mask = 1.0f;
                if (sat < 0.06f && lum > 0.84f) {
                    float t = Math.max(0f, Math.min(1f, (0.95f - lum) / 0.11f));
                    mask = t * t * (3f - 2f * t);
                }

                if (mask <= 0.001f) {
                    out.setRGB(x, y, rgb);
                    continue;
                }

                float k = strength * mask;
                float effLum = Math.max(0.08f, Math.min(1.06f, lum * (1.0f + (lumAdjust - 1.0f) * mask)));
                float tr = tint.getRed() * (0.36f + 0.78f * effLum);
                float tg = tint.getGreen() * (0.36f + 0.78f * effLum);
                float tb = tint.getBlue() * (0.36f + 0.78f * effLum);

                int nr = clamp((int) (r * (1f - k) + tr * k));
                int ng = clamp((int) (g * (1f - k) + tg * k));
                int nb = clamp((int) (b * (1f - k) + tb * k));
                out.setRGB(x, y, (nr << 16) | (ng << 8) | nb);
            }
        }

        // Gắn nhãn tên màu nhỏ gọn ở góc phải dưới đồng bộ với hệ ảnh biến thể FlareHub
        if (label != null && !label.trim().isEmpty()) {
            String cleanLabel = label.trim();
            Graphics2D g2 = out.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Font font = new Font("SansSerif", Font.BOLD, Math.max(15, w / 40));
            g2.setFont(font);
            FontMetrics fm = g2.getFontMetrics();
            int padX = Math.max(14, w / 45);
            int dotSize = Math.max(11, w / 56);
            int pillH = Math.max(32, w / 20);
            int pillW = padX * 2 + dotSize + 9 + fm.stringWidth(cleanLabel);
            int px = Math.max(12, w - pillW - 18);
            int py = Math.max(12, h - pillH - 18);

            g2.setColor(new Color(15, 23, 42, 214));
            g2.fill(new RoundRectangle2D.Float(px, py, pillW, pillH, pillH, pillH));
            g2.setColor(new Color(255, 255, 255, 60));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new RoundRectangle2D.Float(px, py, pillW, pillH, pillH, pillH));

            g2.setColor(tint);
            g2.fillOval(px + padX, py + (pillH - dotSize) / 2, dotSize, dotSize);
            g2.setColor(new Color(255, 255, 255, 195));
            g2.drawOval(px + padX, py + (pillH - dotSize) / 2, dotSize, dotSize);

            g2.setColor(Color.WHITE);
            g2.drawString(cleanLabel, px + padX + dotSize + 9, py + (pillH + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }

        return out;
    }

    private void writeJpg(BufferedImage img, File out) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        ImageWriter writer = writers.next();
        try (FileImageOutputStream fios = new FileImageOutputStream(out)) {
            writer.setOutput(fios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.90f);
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
