package com.aqeel.ai.tools;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Code-enforced safety checks for blocked financial/credential apps, sensitive inputs, and risky labels. */
public final class BlockedApps {
    private static final List<String> BLOCKED_KEYWORDS = Arrays.asList(
            "bank", "banking", "wallet", "payment", "paypal", "paytm", "phonepe",
            "gpay", "tez", "venmo", "cashapp", "zelle", "stripe", "bhim", "upi",
            "credential", "authenticator", "totp", "authy", "1password", "bitwarden",
            "lastpass", "dashlane", "keepass", "password", "passcode", "binance",
            "coinbase", "metamask", "robinhood", "zerodha", "groww", "bkash", "nagad", "rocket", "upay"
    );

    private static final Set<String> BLOCKED_PACKAGES = new HashSet<>(Arrays.asList(
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.paypal.android.p2pmobile",
            "com.venmo",
            "com.squareup.cash",
            "com.google.android.apps.authenticator2",
            "com.authy.authy",
            "com.azure.authenticator",
            "com.agilebits.onepassword",
            "com.x8bit.bitwarden",
            "com.lastpass.lpandroid",
            "com.dashlane",
            "keepass2android.keepass2android"
    ));

    private static final List<String> SENSITIVE_FIELD_HINTS = Arrays.asList(
            "password", "passcode", "pin", "cvv", "cvc", "security code",
            "card number", "credit card", "debit card", "ssn", "aadhaar", "otp"
    );

    private static final List<String> RISKY_TAP_LABELS = Arrays.asList(
            "confirm payment", "place order", "checkout", "purchase", "transfer",
            "publish", "unsend", "delete", "remove", "pay", "buy", "order", "book"
    );

    private BlockedApps() {}

    public static boolean isBlockedApp(String pkg, String name) { return isBlockedAppOrPackage(pkg, name); }

    public static boolean isBlockedAppOrPackage(String packageName, String appName) {
        String pkg = packageName == null ? "" : packageName.toLowerCase(Locale.ROOT);
        String app = appName == null ? "" : appName.toLowerCase(Locale.ROOT);
        if (BLOCKED_PACKAGES.contains(pkg)) return true;
        for (String kw : BLOCKED_KEYWORDS) {
            if (pkg.contains(kw) || app.contains(kw)) return true;
        }
        return false;
    }

    public static boolean isSensitiveTextInput(boolean isPasswordNode, String nodeLabel, String textToType) {
        if (isPasswordNode) return true;
        String low = nodeLabel == null ? "" : nodeLabel.toLowerCase(Locale.ROOT);
        for (String hint : SENSITIVE_FIELD_HINTS) {
            if (low.contains(hint)) return true;
        }
        return containsLuhnCardNumber(textToType == null ? "" : textToType);
    }

    public static boolean isRiskyTapLabel(String label) {
        if (label == null) return false;
        String norm = label.toLowerCase(Locale.ROOT).trim();
        if (norm.isEmpty() || "(no label)".equals(norm)) return false;
        for (String risky : RISKY_TAP_LABELS) {
            if (Pattern.compile("\\b" + Pattern.quote(risky) + "\\b").matcher(norm).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsLuhnCardNumber(String input) {
        Matcher m = Pattern.compile("[\\d\\s-]{13,25}").matcher(input);
        while (m.find()) {
            String digits = m.group().replaceAll("[^0-9]", "");
            if (digits.length() >= 13 && digits.length() <= 19 && passesLuhn(digits)) {
                return true;
            }
        }
        return false;
    }

    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean alternate = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (alternate) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            alternate = !alternate;
        }
        return sum % 10 == 0;
    }
}
