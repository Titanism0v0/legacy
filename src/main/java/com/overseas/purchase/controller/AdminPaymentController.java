package com.overseas.purchase.controller;

import com.overseas.purchase.common.Result;
import com.overseas.purchase.dto.AdminPaymentAdjustmentRequest;
import com.overseas.purchase.dto.AdminPaymentDetailDTO;
import com.overseas.purchase.service.AdminPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/admin/payments")
@RequiredArgsConstructor
public class AdminPaymentController {

    private final AdminPaymentService adminPaymentService;

    @GetMapping("/orders/{orderId}")
    public Result<AdminPaymentDetailDTO> detail(@PathVariable Long orderId, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("role"))) {
            return Result.error(403, "Forbidden");
        }
        try {
            return Result.success(adminPaymentService.detail(orderId));
        } catch (Exception e) {
            return com.overseas.purchase.common.PublicErrorResponse.from("请求处理失败，请稍后重试", e);
        }
    }

    @PutMapping("/orders/{orderId}")
    public Result<AdminPaymentDetailDTO> adjust(@PathVariable Long orderId,
                                                 @RequestBody AdminPaymentAdjustmentRequest adjustment,
                                                 HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("role"))) {
            return Result.error(403, "Forbidden");
        }
        try {
            Long adminUserId = (Long) request.getAttribute("userId");
            return Result.success(adminPaymentService.adjust(orderId, adjustment, adminUserId));
        } catch (Exception e) {
            return com.overseas.purchase.common.PublicErrorResponse.from("请求处理失败，请稍后重试", e);
        }
    }
}
