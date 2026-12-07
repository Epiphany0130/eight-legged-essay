package com.bagu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Jwt jwt = new Jwt();
    private Auth auth = new Auth();
    private Storage storage = new Storage();
    private Ai ai = new Ai();

    public Jwt getJwt() { return jwt; }
    public void setJwt(Jwt jwt) { this.jwt = jwt; }
    public Auth getAuth() { return auth; }
    public void setAuth(Auth auth) { this.auth = auth; }
    public Storage getStorage() { return storage; }
    public void setStorage(Storage storage) { this.storage = storage; }
    public Ai getAi() { return ai; }
    public void setAi(Ai ai) { this.ai = ai; }

    public static class Jwt {
        private String secret;
        private long expirationMs = 604800000L;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMs() { return expirationMs; }
        public void setExpirationMs(long expirationMs) { this.expirationMs = expirationMs; }
    }

    public static class Auth {
        private String registerInviteCode = "bagu2026";
        private String adminUsername = "admin";
        private String adminPassword = "";
        public String getRegisterInviteCode() { return registerInviteCode; }
        public void setRegisterInviteCode(String registerInviteCode) { this.registerInviteCode = registerInviteCode; }
        public String getAdminUsername() { return adminUsername; }
        public void setAdminUsername(String adminUsername) { this.adminUsername = adminUsername; }
        public String getAdminPassword() { return adminPassword; }
        public void setAdminPassword(String adminPassword) { this.adminPassword = adminPassword; }
    }

    public static class Storage {
        private String imageDir = "/opt/eightleggedessay/uploads/images";
        private String imageUrlPrefix = "/eightleggedessay/uploads/images";
        public String getImageDir() { return imageDir; }
        public void setImageDir(String imageDir) { this.imageDir = imageDir; }
        public String getImageUrlPrefix() { return imageUrlPrefix; }
        public void setImageUrlPrefix(String imageUrlPrefix) { this.imageUrlPrefix = imageUrlPrefix; }
    }

    public static class Ai {
        private String baseUrl = "https://api.xiaomimimo.com/v1";
        private String apiKey = "";
        private String model = "mimo-v2.6-flash";
        private int perUserPerMinute = 10;
        private int perUserPerDay = 100;
        private int globalPerDay = 500;
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public int getPerUserPerMinute() { return perUserPerMinute; }
        public void setPerUserPerMinute(int perUserPerMinute) { this.perUserPerMinute = perUserPerMinute; }
        public int getPerUserPerDay() { return perUserPerDay; }
        public void setPerUserPerDay(int perUserPerDay) { this.perUserPerDay = perUserPerDay; }
        public int getGlobalPerDay() { return globalPerDay; }
        public void setGlobalPerDay(int globalPerDay) { this.globalPerDay = globalPerDay; }
    }
}
