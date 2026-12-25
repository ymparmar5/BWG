package com.example.focus;

import com.example.focus.util.PrivateDnsHelper;

import org.junit.Assert;
import org.junit.Test;

public class PrivateDnsHelperTest {

    @Test
    public void testEvaluatePrivateDnsStatus() {
        PrivateDnsHelper.DnsStatus active = PrivateDnsHelper.evaluateStatus(
                "hostname", PrivateDnsHelper.DNS_ADGUARD_FAMILY);
        Assert.assertTrue(active.isFamilyDnsActive);
        Assert.assertTrue(active.isCustomDnsSet);

        PrivateDnsHelper.DnsStatus cf = PrivateDnsHelper.evaluateStatus(
                "hostname", "  FAMILY.CLOUDFLARE-DNS.COM ");
        Assert.assertTrue(cf.isFamilyDnsActive);

        PrivateDnsHelper.DnsStatus custom = PrivateDnsHelper.evaluateStatus(
                "hostname", "dns.example.com");
        Assert.assertFalse(custom.isFamilyDnsActive);
        Assert.assertTrue(custom.isCustomDnsSet);

        PrivateDnsHelper.DnsStatus off = PrivateDnsHelper.evaluateStatus("off", "");
        Assert.assertFalse(off.isFamilyDnsActive);
        Assert.assertFalse(off.isCustomDnsSet);
    }
}
