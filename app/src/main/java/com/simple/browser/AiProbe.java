package com.simple.browser;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 用最小请求探测某个模型在账号下是否可用。 */
public final class AiProbe {

    public static final String ENDPOINT =
            "https://ark.cn-beijing.volces.com/api/v3/chat/completions";

    /** 返回 HTTP 状态码；200 表示 Key 与模型都可用，404 表示未开通，401 表示 Key 无效。 */
    public static int code(String key, String model) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            byte[] data = ("{\"model\":\"" + model
                    + "\",\"messages\":[{\"role\":\"user\",\"content\":\"ping\"}],"
                    + "\"max_tokens\":8,\"thinking\":{\"type\":\"disabled\"}}").getBytes("UTF-8");
            conn.setFixedLengthStreamingMode(data.length);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Authorization", "Bearer " + key);
            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            if (in != null) {
                byte[] buffer = new byte[4096];
                while (in.read(buffer) > 0) {
                    // 读完释放连接
                }
                in.close();
            }
            return code;
        } catch (Throwable e) {
            return -1;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** 本次检测中遇到的第一个有效 HTTP 状态码，用于区分“Key 错”与“模型没开通”。 */
    public static volatile int lastStatus = 0;

    public static java.util.List<String> detect(String key) {
        java.util.List<String> available = new java.util.ArrayList<>();
        lastStatus = 0;
        for (String model : Prefs.AI_MODELS) {
            int status = code(key, model);
            if (lastStatus == 0 && status != -1) {
                lastStatus = status;
            }
            if (status == 200) {
                available.add(model);
            }
        }
        return available;
    }
}
