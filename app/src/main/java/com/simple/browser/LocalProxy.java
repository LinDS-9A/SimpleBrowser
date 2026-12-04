package com.simple.browser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 本地 SOCKS5 服务，把 WebView 的连接转交给远端代理。
 * 远端可以是需要用户名密码的 SOCKS5 或 HTTP 代理，
 * 认证在这一层完成，WebView 只看到一个无认证的本地端口。
 */
public class LocalProxy {

    private final int remoteType;
    private final String remoteHost;
    private final int remotePort;
    private final String user;
    private final String pass;
    /** null 表示全部走远端；非 null 时只有命中的域名走远端，其余直连。 */
    private final java.util.List<String> whitelist;

    private volatile ServerSocket server;
    private volatile boolean running;

    public LocalProxy(int remoteType, String remoteHost, int remotePort,
                      String user, String pass, java.util.List<String> whitelist) {
        this.whitelist = whitelist;
        this.remoteType = remoteType;
        this.remoteHost = remoteHost;
        this.remotePort = remotePort;
        this.user = user == null ? "" : user;
        this.pass = pass == null ? "" : pass;
    }

    /** 在 127.0.0.1 上随机端口启动，返回端口号。 */
    public int start() throws IOException {
        ServerSocket ss = new ServerSocket();
        ss.setReuseAddress(true);
        ss.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
        server = ss;
        running = true;
        Thread t = new Thread(this::acceptLoop, "local-proxy-accept");
        t.setDaemon(true);
        t.start();
        return ss.getLocalPort();
    }

    public void stop() {
        running = false;
        ServerSocket ss = server;
        server = null;
        if (ss != null) {
            try {
                ss.close();
            } catch (IOException ignored) {
                // 关闭时忽略
            }
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                ServerSocket ss = server;
                if (ss == null) {
                    return;
                }
                Socket client = ss.accept();
                Thread t = new Thread(() -> handle(client), "local-proxy-conn");
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (!running) {
                    return;
                }
            }
        }
    }

    // ==================== 单个连接 ====================

    private void handle(Socket client) {
        Socket upstream = null;
        try {
            client.setSoTimeout(30000);
            client.setTcpNoDelay(true);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();

            // SOCKS5 方法协商：只接受“无认证”
            if (in.read() != 0x05) {
                close(client);
                return;
            }
            int count = in.read();
            if (count <= 0) {
                close(client);
                return;
            }
            byte[] methods = new byte[count];
            readFully(in, methods, count);
            out.write(new byte[]{0x05, 0x00});
            out.flush();

            // 请求：只处理 CONNECT
            byte[] head = new byte[4];
            readFully(in, head, 4);
            if (head[0] != 0x05 || head[1] != 0x01) {
                close(client);
                return;
            }
            String host;
            int atyp = head[3] & 0xff;
            if (atyp == 0x01) {
                byte[] addr = new byte[4];
                readFully(in, addr, 4);
                host = InetAddress.getByAddress(addr).getHostAddress();
            } else if (atyp == 0x03) {
                int len = in.read();
                byte[] addr = new byte[len];
                readFully(in, addr, len);
                host = new String(addr, StandardCharsets.UTF_8);
            } else if (atyp == 0x04) {
                byte[] addr = new byte[16];
                readFully(in, addr, 16);
                host = InetAddress.getByAddress(addr).getHostAddress();
            } else {
                close(client);
                return;
            }
            byte[] portBytes = new byte[2];
            readFully(in, portBytes, 2);
            int port = ((portBytes[0] & 0xff) << 8) | (portBytes[1] & 0xff);

            boolean viaUpstream = whitelist == null || matches(host, whitelist);
            upstream = viaUpstream ? openUpstream(host, port) : openDirect(host, port);

            out.write(new byte[]{0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0});
            out.flush();

            client.setSoTimeout(0);
            upstream.setSoTimeout(0);
            relay(client, upstream);
        } catch (Exception e) {
            try {
                OutputStream out = client.getOutputStream();
                out.write(new byte[]{0x05, 0x04, 0x00, 0x01, 0, 0, 0, 0, 0, 0});
                out.flush();
            } catch (Exception ignored) {
                // 客户端已断开
            }
            close(upstream);
            close(client);
        }
    }

    private void relay(Socket client, Socket upstream) {
        Thread back = new Thread(() -> pump(upstream, client), "local-proxy-back");
        back.setDaemon(true);
        back.start();
        pump(client, upstream);
        try {
            back.join(1500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        close(client);
        close(upstream);
    }

    private void pump(Socket from, Socket to) {
        byte[] buffer = new byte[8192];
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
                out.flush();
            }
        } catch (IOException ignored) {
            // 对端关闭
        } finally {
            try {
                from.shutdownInput();
            } catch (IOException ignored) {
                // 忽略
            }
            try {
                to.shutdownOutput();
            } catch (IOException ignored) {
                // 忽略
            }
        }
    }

    // ==================== 连远端 ====================

    /** 直连目标，不经过远端代理（白名单模式下未命中的站点走这里）。 */
    private Socket openDirect(String host, int port) throws IOException {
        Socket socket = new Socket();
        socket.setTcpNoDelay(true);
        socket.connect(new InetSocketAddress(host, port), 10000);
        socket.setSoTimeout(0);
        return socket;
    }

    /** 域名是否命中白名单：支持 example.com 及其子域、*.example.com、带协议的写法。 */
    public static boolean matches(String host, java.util.List<String> rules) {
        if (host == null || rules == null) {
            return false;
        }
        String h = host.trim().toLowerCase();
        if (!h.contains("://")) {
            int colon = h.lastIndexOf(':');
            if (colon > 0 && h.indexOf(':') == colon) {
                h = h.substring(0, colon);
            }
        }
        while (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        if (h.isEmpty()) {
            return false;
        }
        for (String raw : rules) {
            if (raw == null) {
                continue;
            }
            String r = raw.trim().toLowerCase();
            if (r.startsWith("http://")) {
                r = r.substring(7);
            } else if (r.startsWith("https://")) {
                r = r.substring(8);
            }
            int cut = r.indexOf('/');
            if (cut >= 0) {
                r = r.substring(0, cut);
            }
            int q = r.indexOf('?');
            if (q >= 0) {
                r = r.substring(0, q);
            }
            if (r.startsWith("*.")) {
                r = r.substring(2);
            } else if (r.startsWith(".")) {
                r = r.substring(1);
            }
            if (r.isEmpty()) {
                continue;
            }
            if (h.equals(r) || h.endsWith("." + r)) {
                return true;
            }
        }
        return false;
    }

    private Socket openUpstream(String host, int port) throws IOException {
        Socket socket = new Socket();
        socket.setTcpNoDelay(true);
        socket.connect(new InetSocketAddress(remoteHost, remotePort), 10000);
        socket.setSoTimeout(10000);
        if (remoteType == Prefs.PROXY_SOCKS) {
            negotiateSocks(socket, host, port);
        } else {
            openHttpTunnel(socket, host, port);
        }
        socket.setSoTimeout(0);
        return socket;
    }

    /** 与远端 SOCKS5 握手（可含 RFC 1929 认证），再发 CONNECT。 */
    private void negotiateSocks(Socket socket, String host, int port) throws IOException {
        OutputStream out = socket.getOutputStream();
        InputStream in = socket.getInputStream();
        boolean withAuth = !user.isEmpty();

        out.write(withAuth ? new byte[]{0x05, 0x02, 0x00, 0x02} : new byte[]{0x05, 0x01, 0x00});
        out.flush();
        int version = in.read();
        int method = in.read();
        if (version != 0x05 || method < 0) {
            throw new IOException("远端不是 SOCKS5");
        }
        if (method == 0x02) {
            if (!withAuth) {
                throw new IOException("远端要求认证，未配置账号");
            }
            byte[] u = user.getBytes(StandardCharsets.UTF_8);
            byte[] p = pass.getBytes(StandardCharsets.UTF_8);
            byte[] auth = new byte[3 + u.length + p.length];
            auth[0] = 0x01;
            auth[1] = (byte) u.length;
            System.arraycopy(u, 0, auth, 2, u.length);
            auth[2 + u.length] = (byte) p.length;
            System.arraycopy(p, 0, auth, 3 + u.length, p.length);
            out.write(auth);
            out.flush();
            int subVersion = in.read();
            int status = in.read();
            if (subVersion < 0 || status != 0x00) {
                throw new IOException("SOCKS5 认证失败");
            }
        } else if (method != 0x00) {
            throw new IOException("远端拒绝无认证连接");
        }

        byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream req = new ByteArrayOutputStream();
        req.write(0x05);
        req.write(0x01);
        req.write(0x00);
        req.write(0x03);
        req.write(hostBytes.length);
        req.write(hostBytes, 0, hostBytes.length);
        req.write((port >> 8) & 0xff);
        req.write(port & 0xff);
        out.write(req.toByteArray());
        out.flush();

        int ver = in.read();
        int rep = in.read();
        in.read();
        int atyp = in.read();
        if (ver != 0x05 || rep != 0x00) {
            throw new IOException("远端连接目标失败，码 " + rep);
        }
        if (atyp == 0x01) {
            skip(in, 6);
        } else if (atyp == 0x04) {
            skip(in, 18);
        } else if (atyp == 0x03) {
            int len = in.read();
            skip(in, len + 2);
        }
    }

    /** 与远端 HTTP 代理建立 CONNECT 隧道。 */
    private void openHttpTunnel(Socket socket, String host, int port) throws IOException {
        OutputStream out = socket.getOutputStream();
        InputStream in = socket.getInputStream();
        StringBuilder sb = new StringBuilder();
        sb.append("CONNECT ").append(host).append(':').append(port).append(" HTTP/1.1\r\n");
        sb.append("Host: ").append(host).append(':').append(port).append("\r\n");
        if (!user.isEmpty()) {
            String token = Base64.getEncoder().encodeToString(
                    (user + ":" + pass).getBytes(StandardCharsets.UTF_8));
            sb.append("Proxy-Authorization: Basic ").append(token).append("\r\n");
        }
        sb.append("\r\n");
        out.write(sb.toString().getBytes(StandardCharsets.ISO_8859_1));
        out.flush();

        int first = in.read();
        int second = in.read();
        if (first < 0 || second < 0) {
            throw new IOException("远端无响应");
        }
        String statusLine = readLine(in, first, second);
        if (!statusLine.contains(" 200")) {
            throw new IOException("远端拒绝隧道：" + statusLine);
        }
        // 丢掉剩余的响应头
        while (true) {
            String line = readLine(in, in.read(), in.read());
            if (line.isEmpty()) {
                break;
            }
        }
    }

    private String readLine(InputStream in, int first, int second) throws IOException {
        StringBuilder sb = new StringBuilder();
        if (first >= 0) {
            sb.append((char) first);
        }
        if (second >= 0) {
            sb.append((char) second);
        }
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                sb.append((char) c);
            }
        }
        return sb.toString();
    }

    // ==================== 小工具 ====================

    private static void readFully(InputStream in, byte[] target, int length) throws IOException {
        int read = 0;
        while (read < length) {
            int n = in.read(target, read, length - read);
            if (n < 0) {
                throw new IOException("连接中断");
            }
            read += n;
        }
    }

    private static void skip(InputStream in, int count) throws IOException {
        for (int i = 0; i < count; i++) {
            if (in.read() < 0) {
                throw new IOException("连接中断");
            }
        }
    }

    private static void close(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // 忽略
            }
        }
    }
}
