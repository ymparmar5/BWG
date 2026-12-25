package com.example.focus.util;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Inspects Android Private DNS settings (read-only) and guides users to enable
 * a system-wide adult-blocking / SafeSearch family DNS provider.
 */
public class PrivateDnsHelper {

    public static final String DNS_ADGUARD_FAMILY = "family.adguard-dns.com";
    public static final String DNS_CLOUDFLARE_FAMILY = "family.cloudflare-dns.com";
    public static final String DNS_CLEANBROWSING_ADULT = "adult-filter-dns.cleanbrowsing.org";
    public static final String DNS_CLEANBROWSING_FAMILY = "family-filter-dns.cleanbrowsing.org";
    public static final String DNS_OPENDNS_FAMILY = "familyshield.opendns.com";

    private static final Set<String> KNOWN_FAMILY_DNS = new HashSet<>(Arrays.asList(
            DNS_ADGUARD_FAMILY,
            DNS_CLOUDFLARE_FAMILY,
            DNS_CLEANBROWSING_ADULT,
            DNS_CLEANBROWSING_FAMILY,
            DNS_OPENDNS_FAMILY
    ));

    public static class DnsStatus {
        public final boolean isFamilyDnsActive;
        public final boolean isCustomDnsSet;
        public final String mode;
        public final String hostname;

        public DnsStatus(boolean isFamilyDnsActive, boolean isCustomDnsSet, String mode, String hostname) {
            this.isFamilyDnsActive = isFamilyDnsActive;
            this.isCustomDnsSet = isCustomDnsSet;
            this.mode = mode != null ? mode : "";
            this.hostname = hostname != null ? hostname : "";
        }
    }

    public static boolean isKnownFamilyDns(String hostname) {
        if (hostname == null || hostname.trim().isEmpty()) return false;
        return KNOWN_FAMILY_DNS.contains(hostname.trim().toLowerCase(Locale.US));
    }

    public static DnsStatus evaluateStatus(String mode, String specifier) {
        String m = mode != null ? mode.trim().toLowerCase(Locale.US) : "";
        String host = specifier != null ? specifier.trim().toLowerCase(Locale.US) : "";
        if ("hostname".equals(m) && !host.isEmpty()) {
            if (isKnownFamilyDns(host)) {
                return new DnsStatus(true, true, m, host);
            }
            return new DnsStatus(false, true, m, host);
        }
        return new DnsStatus(false, false, m, host);
    }

    public static DnsStatus getStatus(Context context) {
        if (context == null) return new DnsStatus(false, false, "", "");
        try {
            String mode = Settings.Global.getString(context.getContentResolver(), "private_dns_mode");
            String specifier = Settings.Global.getString(context.getContentResolver(), "private_dns_specifier");
            return evaluateStatus(mode, specifier);
        } catch (Exception e) {
            return new DnsStatus(false, false, "", "");
        }
    }

    public static void copyHostnameAndOpenSettings(Context context, String hostname) {
        if (context == null) return;
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && hostname != null && !hostname.isEmpty()) {
                cm.setPrimaryClip(ClipData.newPlainText("Family Private DNS", hostname));
                Toast.makeText(context, "Copied: " + hostname + " — paste into Private DNS", Toast.LENGTH_LONG).show();
            }
        } catch (Exception ignored) {}

        try {
            Intent intent = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Settings.ACTION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(fallback);
            } catch (Exception ignored) {}
        }
    }
}
