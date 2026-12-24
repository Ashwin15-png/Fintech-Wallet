package com.learning.projectone.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "finwallet")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Demo demo = new Demo();
    private Risk risk = new Risk();
    private WalletConfig wallet = new WalletConfig();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Demo getDemo() {
        return demo;
    }

    public void setDemo(Demo demo) {
        this.demo = demo;
    }

    public Risk getRisk() {
        return risk;
    }

    public void setRisk(Risk risk) {
        this.risk = risk;
    }

    public WalletConfig getWallet() {
        return wallet;
    }

    public void setWallet(WalletConfig wallet) {
        this.wallet = wallet;
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 86400000L;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }

    public static class Demo {
        private boolean enabled = false;
        private boolean seedOnStartup = false;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isSeedOnStartup() {
            return seedOnStartup;
        }

        public void setSeedOnStartup(boolean seedOnStartup) {
            this.seedOnStartup = seedOnStartup;
        }
    }

    public static class Risk {
        private BigDecimal highAmountThreshold = new BigDecimal("25000.00");
        private BigDecimal mediumAmountThreshold = new BigDecimal("10000.00");
        private int burstWindowSeconds = 120;
        private int burstMaxTransfers = 3;

        public BigDecimal getHighAmountThreshold() {
            return highAmountThreshold;
        }

        public void setHighAmountThreshold(BigDecimal highAmountThreshold) {
            this.highAmountThreshold = highAmountThreshold;
        }

        public BigDecimal getMediumAmountThreshold() {
            return mediumAmountThreshold;
        }

        public void setMediumAmountThreshold(BigDecimal mediumAmountThreshold) {
            this.mediumAmountThreshold = mediumAmountThreshold;
        }

        public int getBurstWindowSeconds() {
            return burstWindowSeconds;
        }

        public void setBurstWindowSeconds(int burstWindowSeconds) {
            this.burstWindowSeconds = burstWindowSeconds;
        }

        public int getBurstMaxTransfers() {
            return burstMaxTransfers;
        }

        public void setBurstMaxTransfers(int burstMaxTransfers) {
            this.burstMaxTransfers = burstMaxTransfers;
        }
    }

    public static class WalletConfig {
        private BigDecimal lowBalanceThreshold = new BigDecimal("500.00");

        public BigDecimal getLowBalanceThreshold() {
            return lowBalanceThreshold;
        }

        public void setLowBalanceThreshold(BigDecimal lowBalanceThreshold) {
            this.lowBalanceThreshold = lowBalanceThreshold;
        }
    }
}

