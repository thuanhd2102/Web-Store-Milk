package com.n3.mebe.shared.web;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/order/list");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void idIsInLogsAndResponse_thenCleanedUp() throws Exception {
        String[] seen = new String[1];
        filter.doFilter(request, response, (q, s) -> seen[0] = MDC.get("requestId"));

        assertThat(seen[0]).isNotBlank().isEqualTo(response.getHeader(RequestIdFilter.HEADER));
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void safeIncomingId_isKept_unsafeOneIsReplaced() throws Exception {
        request.addHeader(RequestIdFilter.HEADER, "proxy-12345678");
        filter.doFilter(request, response, (q, s) -> { });
        assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("proxy-12345678");

        MockHttpServletRequest forged = new MockHttpServletRequest("GET", "/");
        forged.addHeader(RequestIdFilter.HEADER, "abcdefgh\nERROR dòng log giả");
        MockHttpServletResponse other = new MockHttpServletResponse();
        filter.doFilter(forged, other, (q, s) -> { });
        assertThat(other.getHeader(RequestIdFilter.HEADER)).doesNotContain("ERROR");
    }

    @Test
    void failure_stillCleansUp() {
        assertThatThrownBy(() -> filter.doFilter(request, response, (q, s) -> {
            throw new IllegalStateException("x");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(MDC.get("requestId")).isNull();
    }
}
