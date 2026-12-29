package com.example.DATN.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Chuyển đổi số tiền VNĐ sang chữ tiếng Việt chuẩn kế toán / hóa đơn điện tử
 * (VD: 28.111.000 -> "Hai mươi tám triệu một trăm mười một nghìn đồng chẵn.")
 */
public final class VietnameseNumberToWords {

    private static final String[] DIGITS = {
            "không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"
    };

    private static final String[] SCALES = {
            "", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"
    };

    private VietnameseNumberToWords() {}

    public static String toCurrencyText(BigDecimal amount) {
        if (amount == null) {
            return "Không đồng.";
        }
        long rounded = amount.setScale(0, RoundingMode.HALF_UP).longValue();
        return toCurrencyText(rounded);
    }

    public static String toCurrencyText(long value) {
        if (value == 0L) {
            return "Không đồng.";
        }
        boolean negative = value < 0;
        long abs = Math.abs(value);

        int[] groups = new int[6];
        int groupCount = 0;
        while (abs > 0 && groupCount < groups.length) {
            groups[groupCount++] = (int) (abs % 1000L);
            abs /= 1000L;
        }

        StringBuilder sb = new StringBuilder();
        if (negative) {
            sb.append("âm ");
        }

        boolean hasHigherGroup = false;
        for (int i = groupCount - 1; i >= 0; i--) {
            int g = groups[i];
            if (g == 0) {
                continue;
            }
            String groupWords = readThreeDigits(g, hasHigherGroup);
            if (!groupWords.isEmpty()) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') {
                    sb.append(' ');
                }
                sb.append(groupWords);
                if (!SCALES[i].isEmpty()) {
                    sb.append(' ').append(SCALES[i]);
                }
                hasHigherGroup = true;
            }
        }

        String text = sb.toString().trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) {
            return "Không đồng.";
        }
        String capitalized = Character.toUpperCase(text.charAt(0)) + text.substring(1);
        return capitalized + " đồng chẵn.";
    }

    private static String readThreeDigits(int number, boolean fullHundreds) {
        int hundreds = number / 100;
        int tens = (number % 100) / 10;
        int units = number % 10;

        StringBuilder sb = new StringBuilder();

        if (hundreds > 0 || fullHundreds) {
            sb.append(DIGITS[hundreds]).append(" trăm");
        }

        if (tens == 0) {
            if (units > 0) {
                if (sb.length() > 0) {
                    sb.append(" linh ");
                }
                sb.append(DIGITS[units]);
            }
        } else if (tens == 1) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append("mười");
            if (units == 5) {
                sb.append(" lăm");
            } else if (units > 0) {
                sb.append(' ').append(DIGITS[units]);
            }
        } else {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(DIGITS[tens]).append(" mươi");
            if (units == 1) {
                sb.append(" mốt");
            } else if (units == 4) {
                sb.append(" tư");
            } else if (units == 5) {
                sb.append(" lăm");
            } else if (units > 0) {
                sb.append(' ').append(DIGITS[units]);
            }
        }

        return sb.toString().trim();
    }
}
