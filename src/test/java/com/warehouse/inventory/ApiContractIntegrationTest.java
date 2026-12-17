package com.warehouse.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiContractIntegrationTest extends IntegrationTestSupport {
    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Test
    void fullRestWorkflowUsesUnifiedResponseAndErrorFormat() throws Exception {
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"api_operator",
                                  "password":"secret123",
                                  "confirmPassword":"secret123",
                                  "displayName":"接口操作员"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("api_operator"))
                .andReturn();
        String token = objectMapper.readTree(
                registerResult.getResponse().getContentAsString(StandardCharsets.UTF_8)
        ).path("data").path("token").asText();
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .defaultRequest(get("/").header("Authorization", "Bearer " + token))
                .build();

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty());

        JsonNode product = postData("/api/products", """
                {
                  "code": "api-001",
                  "name": "接口测试商品",
                  "specification": "A-1",
                  "unit": "件",
                  "safetyStock": 6,
                  "initialStock": 8,
                  "unitCost": 10
                }
                """);
        long productId = product.path("id").asLong();
        assertTrue(productId > 0);
        mockMvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("API-001"))
                .andExpect(jsonPath("$.data.stockValue").value(80.0));

        JsonNode updated = putData("/api/products/" + productId, """
                {
                  "code": "api-001",
                  "name": "接口测试商品（更新）",
                  "specification": "A-2",
                  "unit": "件",
                  "safetyStock": 6
                }
                """);
        assertTrue(updated.path("name").asText().contains("更新"));
        mockMvc.perform(get("/api/products").param("keyword", "api-001").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        JsonNode inbound = postData("/api/inbound-orders", """
                {
                  "supplier": "接口测试供应商",
                  "remark": "接口联调",
                  "createdBy": "接口测试员",
                  "items": [
                    {"productId": %d, "quantity": 4, "unitCost": 12, "remark": "批次1"}
                  ]
                }
                """.formatted(productId));
        long inboundId = inbound.path("order").path("id").asLong();
        mockMvc.perform(get("/api/inbound-orders").param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
        mockMvc.perform(get("/api/inbound-orders/{id}", inboundId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1));
        mockMvc.perform(post("/api/inbound-orders/{id}/approve", inboundId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"审核员\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.totalQuantity").value(4.0));

        JsonNode draftInbound = postData("/api/inbound-orders", """
                {
                  "supplier": "待撤销供应商",
                  "createdBy": "接口测试员",
                  "items": [{"productId": %d, "quantity": 1, "unitCost": 11}]
                }
                """.formatted(productId));
        long draftInboundId = draftInbound.path("order").path("id").asLong();
        mockMvc.perform(post("/api/inbound-orders/{id}/cancel", draftInboundId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"接口测试员\",\"reason\":\"测试撤销\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("CANCELLED"));

        JsonNode outbound = postData("/api/outbound-orders", """
                {
                  "recipient": "接口测试车间",
                  "remark": "领料",
                  "createdBy": "接口测试员",
                  "items": [{"productId": %d, "quantity": 3, "unitPrice": 18}]
                }
                """.formatted(productId));
        long outboundId = outbound.path("order").path("id").asLong();
        mockMvc.perform(get("/api/outbound-orders").param("keyword", "接口"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
        mockMvc.perform(get("/api/outbound-orders/{id}", outboundId))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/outbound-orders/{id}/approve", outboundId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"审核员\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("APPROVED"));

        JsonNode draftOutbound = postData("/api/outbound-orders", """
                {
                  "recipient": "接口测试车间",
                  "createdBy": "接口测试员",
                  "items": [{"productId": %d, "quantity": 1, "unitPrice": 18}]
                }
                """.formatted(productId));
        long draftOutboundId = draftOutbound.path("order").path("id").asLong();
        mockMvc.perform(post("/api/outbound-orders/{id}/cancel", draftOutboundId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"接口测试员\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("CANCELLED"));

        JsonNode stocktake = postData("/api/stocktakes", """
                {
                  "countDate": "%s",
                  "remark": "接口盘点",
                  "createdBy": "盘点员",
                  "items": [{"productId": %d, "actualQuantity": 5}]
                }
                """.formatted(java.time.LocalDate.now(), productId));
        long stocktakeId = stocktake.path("order").path("id").asLong();
        mockMvc.perform(get("/api/stocktakes").param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
        mockMvc.perform(get("/api/stocktakes/{id}", stocktakeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].differenceQuantity").value(-4.0));
        mockMvc.perform(post("/api/stocktakes/{id}/approve", stocktakeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"仓库主管\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("APPROVED"));

        JsonNode draftStocktake = postData("/api/stocktakes", """
                {
                  "countDate": "%s",
                  "createdBy": "盘点员",
                  "items": [{"productId": %d, "actualQuantity": 5}]
                }
                """.formatted(java.time.LocalDate.now(), productId));
        long draftStocktakeId = draftStocktake.path("order").path("id").asLong();
        mockMvc.perform(post("/api/stocktakes/{id}/cancel", draftStocktakeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operator\":\"盘点员\",\"reason\":\"取消\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("CANCELLED"));

        mockMvc.perform(get("/api/alerts").param("openOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].suggestedQuantity").value(7.0));
        mockMvc.perform(post("/api/alerts/scan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));

        mockMvc.perform(get("/api/movements")
                        .param("productId", String.valueOf(productId))
                        .param("businessType", "INBOUND")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].direction").value("IN"));

        mockMvc.perform(get("/api/reports/monthly").param("month", YearMonth.now().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value(YearMonth.now().toString()))
                .andExpect(jsonPath("$.data.rows.length()").value(1));
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeProducts").value(1))
                .andExpect(jsonPath("$.data.totalStockQuantity").value(5.0));

        mockMvc.perform(delete("/api/products/{id}", productId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("不能删除")));

        JsonNode emptyProduct = postData("/api/products", """
                {
                  "code": "api-002", "name": "空库存商品", "specification": "B-1", "unit": "件",
                  "safetyStock": 1, "initialStock": 0, "unitCost": 2
                }
                """);
        long emptyId = emptyProduct.path("id").asLong();
        mockMvc.perform(delete("/api/products/{id}", emptyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        mockMvc.perform(post("/api/products/{id}/restore", emptyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(get("/api/products/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("商品不存在"));
        mockMvc.perform(get("/api/movements").param("businessType", "NOT_A_TYPE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请求参数格式不正确"));
        mockMvc.perform(get("/api/reports/monthly").param("month", "bad-month"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("月份格式应为 YYYY-MM"));
        mockMvc.perform(post("/api/inbound-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplier":"S","createdBy":"U","items":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("至少需要一条")));
    }

    private JsonNode postData(String url, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
    }

    private JsonNode putData(String url, String body) throws Exception {
        MvcResult result = mockMvc.perform(put(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
    }
}
