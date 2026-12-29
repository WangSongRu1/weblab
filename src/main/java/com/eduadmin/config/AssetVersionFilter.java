package com.eduadmin.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 页面资源版本自动刷新 [B1]
 *
 * 问题：前端静态资源原先依赖人工维护的 ?v=20261230b 版本号，改动后若忘记改版本号，
 * 浏览器会继续使用缓存中的旧 JS/CSS，出现「HTML 是新的、脚本是旧的」的错位
 * （如课表网格空白、课程没有分类）。
 *
 * 方案：
 *   1. 每次服务启动生成一个启动版本号（BOOT_VERSION），把 HTML 中所有 ?v=xxx 统一改写为 ?v=启动版本号；
 *   2. HTML 响应标记 Cache-Control: no-store，保证页面本身永远拿最新的资源地址；
 *   3. JS/CSS 仍走 no-cache 协商缓存，同一次启动内可正常缓存，重启后地址变化立即失效。
 * 因此每次重启服务后，任何普通刷新都能拿到配套的新资源，不再依赖手工改版本号。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AssetVersionFilter extends OncePerRequestFilter {

    /** 启动版本号：每次启动不同，作为静态资源 URL 的查询参数 */
    private static final String BOOT_VERSION = Long.toString(System.currentTimeMillis(), 36);

    /** 匹配 HTML 中静态资源地址上的 ?v=xxx 参数 */
    private static final Pattern VERSION_PARAM = Pattern.compile("\\?v=[A-Za-z0-9._-]+");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean isHtml = "GET".equalsIgnoreCase(request.getMethod())
                && (path.equals("/") || path.endsWith(".html"));
        if (!isHtml) {
            chain.doFilter(request, response);
            return;
        }

        BufferedResponse buffered = new BufferedResponse(response);
        chain.doFilter(request, buffered);

        byte[] raw = buffered.getBody();
        String contentType = buffered.getContentType();
        boolean html = contentType != null && contentType.toLowerCase().contains("text/html");
        byte[] output = raw;

        if (html && raw.length > 0) {
            String text = new String(raw, StandardCharsets.UTF_8);
            text = VERSION_PARAM.matcher(text).replaceAll("?v=" + BOOT_VERSION);
            output = text.getBytes(StandardCharsets.UTF_8);
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
            response.setContentLength(output.length);
        }

        ServletOutputStream out = response.getOutputStream();
        out.write(output);
        out.flush();
    }

    /** 缓存响应体，便于在写出前改写 HTML 中的资源版本号 */
    private static class BufferedResponse extends HttpServletResponseWrapper {
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream(8192);
        private ServletOutputStream stream;
        private PrintWriter writer;

        BufferedResponse(HttpServletResponse response) {
            super(response);
        }

        @Override
        public ServletOutputStream getOutputStream() {
            if (stream == null) {
                stream = new ServletOutputStream() {
                    @Override
                    public boolean isReady() {
                        return true;
                    }

                    @Override
                    public void setWriteListener(WriteListener listener) {
                        // 同步输出，无需异步监听
                    }

                    @Override
                    public void write(int b) {
                        buffer.write(b);
                    }

                    @Override
                    public void write(byte[] b, int off, int len) {
                        buffer.write(b, off, len);
                    }
                };
            }
            return stream;
        }

        @Override
        public PrintWriter getWriter() {
            if (writer == null) {
                writer = new PrintWriter(new OutputStreamWriter(buffer, StandardCharsets.UTF_8), true);
            }
            return writer;
        }

        @Override
        public void flushBuffer() {
            // 下游 flush 只刷新本地缓存，等版本号改写完再统一写出
            if (writer != null) {
                writer.flush();
            }
        }

        @Override
        public boolean isCommitted() {
            return false;
        }

        @Override
        public void resetBuffer() {
            buffer.reset();
        }

        byte[] getBody() {
            if (writer != null) {
                writer.flush();
            }
            return buffer.toByteArray();
        }
    }
}
