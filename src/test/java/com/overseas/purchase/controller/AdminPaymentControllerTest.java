package com.overseas.purchase.controller;

import com.overseas.purchase.dto.AdminPaymentAdjustmentRequest;
import com.overseas.purchase.dto.AdminPaymentDetailDTO;
import com.overseas.purchase.service.AdminPaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminPaymentControllerTest {

    private AdminPaymentService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AdminPaymentService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminPaymentController(service)).build();
    }

    @Test
    void nonAdminCannotReadPaymentDetail() throws Exception {
        mockMvc.perform(get("/admin/payments/orders/10")
                        .requestAttr("userId", 20L)
                        .requestAttr("role", "SELLER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));

        verifyNoInteractions(service);
    }

    @Test
    void adminAdjustmentPassesAllowlistedDtoAndIdentity() throws Exception {
        AdminPaymentDetailDTO detail = new AdminPaymentDetailDTO();
        detail.setOrderId(10L);
        when(service.adjust(any(), any(), any())).thenReturn(detail);

        mockMvc.perform(put("/admin/payments/orders/10")
                        .requestAttr("userId", 1L)
                        .requestAttr("role", "ADMIN")
                        .contentType(APPLICATION_JSON)
                        .content("{\"transactionStatus\":\"SUCCESS\",\"adminRemark\":\"reviewed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.orderId").value(10));

        verify(service).adjust(org.mockito.ArgumentMatchers.eq(10L),
                any(AdminPaymentAdjustmentRequest.class), org.mockito.ArgumentMatchers.eq(1L));
    }
}
