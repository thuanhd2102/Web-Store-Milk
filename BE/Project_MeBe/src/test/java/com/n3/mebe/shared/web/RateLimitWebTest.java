package com.n3.mebe.shared.web;

import com.n3.mebe.shared.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SuppressWarnings("unchecked")
class RateLimitWebTest {

    @RestController
    static class DemoController {
        // Cửa sổ rất dài để test không rơi đúng lúc chuyển cửa sổ
        @RateLimit(name = "demo", max = 2, windowSeconds = 1_000_000_000)
        @GetMapping("/limited")
        String limited() {
            return "ok";
        }

        @GetMapping("/free")
        String free() {
            return "ok";
        }
    }

    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenReturn(values);
        Map<String, Long> counts = new HashMap<>();
        when(values.increment(anyString())).thenAnswer(i -> counts.merge(i.getArgument(0), 1L, Long::sum));
        mvc = MockMvcBuilders.standaloneSetup(new DemoController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new RateLimitInterceptor(redis)).build();
    }

    @Test
    void overLimit_gets429Json_onlyForThatIpAndEndpoint() throws Exception {
        call("/limited", "1.1.1.1").andExpect(status().isOk());
        call("/limited", "1.1.1.1").andExpect(status().isOk());
        call("/limited", "1.1.1.1").andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message").isNotEmpty());

        call("/limited", "2.2.2.2").andExpect(status().isOk());
        call("/free", "1.1.1.1").andExpect(status().isOk());
    }

    @Test
    void redisDown_letsRequestsThrough() throws Exception {
        when(values.increment(anyString())).thenThrow(new RedisConnectionFailureException("down"));
        for (int i = 0; i < 5; i++) {
            call("/limited", "1.1.1.1").andExpect(status().isOk());
        }
    }

    private org.springframework.test.web.servlet.ResultActions call(String url, String ip) throws Exception {
        return mvc.perform(get(url).with(request -> {
            request.setRemoteAddr(ip);
            return request;
        }));
    }
}
