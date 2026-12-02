package com.fpolizzi.smartlead.config;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void setsResponseHeaderAndMdcDuringRequest() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        String[] seenInChain = new String[1];
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seenInChain[0] = MDC.get(RequestIdFilter.MDC_KEY);
            }
        };

        filter.doFilter(new MockHttpServletRequest("POST", "/messages"), response, chain);

        String headerId = response.getHeader(RequestIdFilter.HEADER);
        assertThat(headerId).hasSize(8);
        assertThat(seenInChain[0]).isEqualTo(headerId);
    }

    @Test
    void clearsMdcAfterRequest() throws Exception {
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void ignoresClientSuppliedRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestIdFilter.HEADER, "attacker\nforged");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestIdFilter.HEADER)).hasSize(8).doesNotContain("\n");
    }
}
