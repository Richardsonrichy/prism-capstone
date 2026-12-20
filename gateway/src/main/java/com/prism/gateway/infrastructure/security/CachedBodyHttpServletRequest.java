
package com.prism.gateway.infrastructure.security;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class CachedBodyHttpServletRequest
        extends HttpServletRequestWrapper {

    private final byte[] cachedBody;

  public CachedBodyHttpServletRequest(HttpServletRequest request)
        throws IOException {
    super(request);

    ServletInputStream inputStream = request.getInputStream();

    this.cachedBody = inputStream == null
            ? new byte[0]
            : inputStream.readAllBytes();
}

    public byte[] getCachedBody() {
        return cachedBody.clone();
    }

    @Override
    public ServletInputStream getInputStream() {

        ByteArrayInputStream inputStream =
                new ByteArrayInputStream(cachedBody);

        return new ServletInputStream() {

            @Override
            public int read() {
                return inputStream.read();
            }

            @Override
            public boolean isFinished() {
                return inputStream.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
                throw new UnsupportedOperationException(
                        "Asynchronous reading is not supported"
                );
            }
        };
    }

    @Override
    public BufferedReader getReader() {

        Charset charset = getCharacterEncoding() != null
                ? Charset.forName(getCharacterEncoding())
                : StandardCharsets.UTF_8;

        return new BufferedReader(
                new InputStreamReader(getInputStream(), charset)
        );
    }
}
