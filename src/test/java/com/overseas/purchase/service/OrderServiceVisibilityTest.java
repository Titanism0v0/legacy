package com.overseas.purchase.service;

import com.overseas.purchase.dto.OrderDTO;
import com.overseas.purchase.entity.Order;
import com.overseas.purchase.mapper.AddressMapper;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.ProductMapper;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceVisibilityTest {

    private OrderMapper orderMapper;
    private Order order;
    private OrderService service;

    @BeforeEach
    void setUp() {
        orderMapper = mock(OrderMapper.class);
        order = new Order();
        order.setId(7L);
        order.setBuyerId(20L);
        order.setSellerId(30L);
        order.setBuyerHidden(0);
        order.setSellerHidden(0);
        order.setDeleted(0);
        when(orderMapper.selectById(7L)).thenReturn(order);

        service = new OrderService(orderMapper, mock(ProductMapper.class), mock(UserMapper.class),
                mock(AddressMapper.class), mock(CrossBorderPricingService.class),
                mock(CrossBorderComplianceService.class), mock(AdminAuditModerationService.class),
                mock(OrderFulfillmentService.class));
    }

    @Test
    void buyerHidesOnlyBuyerView() {
        service.hideOrderForActor(7L, 20L, "BUYER");

        assertThat(order.getBuyerHidden()).isEqualTo(1);
        assertThat(order.getSellerHidden()).isEqualTo(0);
        verify(orderMapper).updateById(order);
    }

    @Test
    void sellerHidesOnlySellerView() {
        service.hideOrderForActor(7L, 30L, "SELLER");

        assertThat(order.getBuyerHidden()).isEqualTo(0);
        assertThat(order.getSellerHidden()).isEqualTo(1);
        verify(orderMapper).updateById(order);
    }

    @Test
    void unrelatedActorCannotHideOrder() {
        assertThatThrownBy(() -> service.hideOrderForActor(7L, 99L, "BUYER"))
                .hasMessage("No permission");
    }

    @Test
    void administratorCannotHideFinancialOrder() {
        assertThatThrownBy(() -> service.hideOrderForActor(7L, 1L, "ADMIN"))
                .hasMessage("Administrators cannot hide financial orders");
    }

    @Test
    void ownHiddenFlagBlocksActorButNotOtherPartyOrAdministrator() {
        OrderDTO dto = new OrderDTO();
        dto.setBuyerId(20L);
        dto.setSellerId(30L);
        dto.setBuyerHidden(1);
        dto.setSellerHidden(0);

        assertThat(service.canActorSee(dto, 20L, "BUYER")).isFalse();
        assertThat(service.canActorSee(dto, 30L, "SELLER")).isTrue();
        assertThat(service.canActorSee(dto, 1L, "ADMIN")).isTrue();
        assertThat(service.canActorSee(dto, 99L, "BUYER")).isFalse();
    }
}
