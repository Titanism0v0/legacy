<template>
  <div class="orders-page">
    <h2>我的订单</h2>
    <el-tabs v-model="activeTab" @tab-click="loadOrders">
      <el-tab-pane label="全部" name="" />
      <el-tab-pane label="待付款" name="PENDING_PAYMENT" />
      <el-tab-pane label="支付处理中" name="PAYMENT_PROCESSING" />
      <el-tab-pane label="待审核" name="PENDING_AUDIT" />
      <el-tab-pane label="待发货" name="PENDING_SHIPMENT" />
      <el-tab-pane label="采购中" name="PURCHASING" />
      <el-tab-pane label="跨境运输" name="INTL_SHIPPING" />
      <el-tab-pane label="清关中" name="CUSTOMS_CLEARANCE" />
      <el-tab-pane label="国内配送" name="DOMESTIC_SHIPPING" />
      <el-tab-pane label="已发货" name="SHIPPED" />
      <el-tab-pane label="已完成" name="COMPLETED" />
    </el-tabs>

    <el-table :data="orderList" v-loading="loading" empty-text="暂无订单" style="width: 100%">
      <el-table-column prop="orderNo" label="订单号" width="190" />
      <el-table-column label="商品" min-width="190">
        <template slot-scope="scope">
          <div class="product-cell">
            <img :src="scope.row.productImage || '/placeholder.svg'" alt="商品图片" class="product-img" />
            <span>{{ scope.row.productTitle || '商品信息不可用' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="费用明细" width="250">
        <template slot-scope="scope">
          <div>商品小计：{{ formatOrderAmount(scope.row, scope.row.subtotalPrice) }}</div>
          <div>国际运费：{{ formatOrderAmount(scope.row, scope.row.internationalShippingFeeSnapshot) }}</div>
          <div>保险费：{{ formatOrderAmount(scope.row, scope.row.insuranceFeeSnapshot) }}</div>
          <div>税费：{{ formatOrderAmount(scope.row, scope.row.taxEstimatedAmount) }}</div>
          <strong>合计：{{ formatOrderAmount(scope.row, scope.row.totalPrice) }}</strong>
        </template>
      </el-table-column>
      <el-table-column label="清关状态" width="130">
        <template slot-scope="scope">{{ getCustomsStatusText(scope.row.customsClearanceStatus) }}</template>
      </el-table-column>
      <el-table-column label="订单状态" width="130">
        <template slot-scope="scope">
          <el-tag :type="getStatusType(scope.row.status)">{{ getOrderStatusText(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="退款状态" width="130">
        <template slot-scope="scope">{{ getRefundStatusText(scope.row.refundStatus || 'NONE') }}</template>
      </el-table-column>
      <el-table-column label="操作" min-width="390" fixed="right">
        <template slot-scope="scope">
          <el-button size="mini" @click="viewDetail(scope.row)">详情</el-button>
          <el-button size="mini" type="info" @click="contactPeer(scope.row)">
            {{ isSellerRole ? '联系买家' : '联系商家' }}
          </el-button>
          <el-button
            v-if="canPay(scope.row)"
            size="mini"
            type="primary"
            @click="payOrder(scope.row.id)"
          >支付</el-button>
          <el-button
            v-if="scope.row.status === 'SHIPPED' && !isSellerRole"
            size="mini"
            type="success"
            @click="confirmReceipt(scope.row.id)"
          >确认收货</el-button>
          <el-button
            v-if="!isSellerRole && (scope.row.status === 'SHIPPED' || scope.row.status === 'COMPLETED')"
            size="mini"
            @click="applyAfterSales(scope.row.id)"
          >申请售后</el-button>
          <el-button size="mini" type="danger" plain @click="deleteOrder(scope.row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog title="订单支付" :visible.sync="paymentDialogVisible" width="480px" @closed="closePaymentDialog">
      <div class="payment-box">
        <p>订单号：{{ paymentInfo.orderNo || '-' }}</p>
        <p class="payment-amount">支付金额：{{ formatLiteralPrice(paymentInfo.amount, paymentInfo.currency) }}</p>
        <template v-if="paymentInfo.historical">
          <el-alert
            title="历史人工支付记录，相关私有凭证已按数据治理策略清理"
            type="info"
            :closable="false"
            show-icon
          />
        </template>
        <template v-else>
          <p>{{ paymentInfo.paymentTip || '请扫描动态二维码完成支付' }}</p>
          <img v-if="paymentInfo.qrCodeImage" :src="paymentInfo.qrCodeImage" alt="支付二维码" class="payment-qrcode" />
          <el-empty v-else description="暂未获取到支付二维码" :image-size="80" />
          <p>支付状态：{{ getPaymentStatusText(paymentStatus.txnStatus || paymentInfo.txnStatus || paymentInfo.status) }}</p>
          <p>订单状态：{{ getOrderStatusText(paymentStatus.orderStatus || 'PAYMENT_PROCESSING') }}</p>
          <p class="payment-hint">页面会自动查询支付状态，本地回调不可达时请在付款后保持弹窗数秒。</p>
        </template>
      </div>
      <span slot="footer">
        <el-button @click="closePaymentDialog">关闭</el-button>
        <el-button
          v-if="!paymentInfo.historical"
          type="primary"
          :loading="paymentStatusLoading"
          @click="refreshPaymentStatus(true)"
        >刷新支付状态</el-button>
      </span>
    </el-dialog>

    <el-dialog title="订单详情" :visible.sync="detailVisible" width="760px">
      <el-descriptions v-if="currentOrder" :column="2" border>
        <el-descriptions-item label="订单号">{{ currentOrder.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">{{ getOrderStatusText(currentOrder.status) }}</el-descriptions-item>
        <el-descriptions-item label="支付币种">{{ currentOrder.paymentCurrencySnapshot || 'CNY' }}</el-descriptions-item>
        <el-descriptions-item label="计税口径">{{ getTaxModeText(currentOrder.taxModeSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="收货人">{{ currentOrder.receiverName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentOrder.receiverPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="2">{{ currentOrder.fullAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item label="商品小计">{{ formatOrderAmount(currentOrder, currentOrder.subtotalPrice) }}</el-descriptions-item>
        <el-descriptions-item label="国际运费">{{ formatOrderAmount(currentOrder, currentOrder.internationalShippingFeeSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="保险费">{{ formatOrderAmount(currentOrder, currentOrder.insuranceFeeSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="税费">{{ formatOrderAmount(currentOrder, currentOrder.taxEstimatedAmount) }}</el-descriptions-item>
        <el-descriptions-item label="订单合计">{{ formatOrderAmount(currentOrder, currentOrder.totalPrice) }}</el-descriptions-item>
        <el-descriptions-item label="清关状态">{{ getCustomsStatusText(currentOrder.customsClearanceStatus) }}</el-descriptions-item>
        <el-descriptions-item label="退款状态">{{ getRefundStatusText(currentOrder.refundStatus || 'NONE') }}</el-descriptions-item>
      </el-descriptions>
      <span slot="footer"><el-button @click="detailVisible = false">关闭</el-button></span>
    </el-dialog>
  </div>
</template>

<script>
import { formatPriceDisplay } from '@/utils/currency'
import {
  getCustomsStatusText,
  getOrderStatusText,
  getPaymentStatusText,
  getRefundStatusText,
  getTaxModeText
} from '@/utils/displayText'
import { orderApi, paymentApi } from '../api'

export default {
  name: 'OrdersPage',
  data() {
    return {
      activeTab: '',
      orderList: [],
      loading: false,
      paymentDialogVisible: false,
      paymentInfo: {},
      paymentStatus: {},
      paymentStatusLoading: false,
      paymentPollTimer: null,
      currentPaymentOrderId: null,
      detailVisible: false,
      currentOrder: null
    }
  },
  computed: {
    isSellerRole() {
      const user = this.$store.state.user
      return Boolean(user && user.role === 'SELLER')
    }
  },
  created() {
    this.loadOrders()
  },
  beforeDestroy() {
    this.stopPaymentPolling()
  },
  methods: {
    getCustomsStatusText,
    getOrderStatusText,
    getPaymentStatusText,
    getRefundStatusText,
    getTaxModeText,
    async loadOrders() {
      this.loading = true
      try {
        const res = await orderApi.getOrderList({ status: this.activeTab })
        this.orderList = res.data || []
      } catch (error) {
        this.orderList = []
        this.$message.error(error.message || '订单加载失败，请稍后重试')
      } finally {
        this.loading = false
      }
    },
    canPay(order) {
      return !this.isSellerRole && !this.isHistorical(order) &&
        (order.status === 'PENDING_PAYMENT' || order.status === 'PAYMENT_PROCESSING')
    },
    isHistorical(order) {
      return Boolean(order && String(order.paymentChannel || '').toUpperCase() === 'LEGACY_QR')
    },
    getStatusType(status) {
      if (status === 'COMPLETED') return 'success'
      if (status === 'CANCELLED') return 'danger'
      if (status === 'PENDING_PAYMENT' || status === 'PAYMENT_PROCESSING') return 'warning'
      return 'info'
    },
    async payOrder(id) {
      try {
        const res = await paymentApi.prepay(id)
        this.paymentInfo = res.data || {}
        this.paymentStatus = {
          txnStatus: this.paymentInfo.txnStatus || this.paymentInfo.status,
          orderStatus: 'PAYMENT_PROCESSING'
        }
        this.currentPaymentOrderId = id
        this.paymentDialogVisible = true
        this.startPaymentPolling()
      } catch (error) {
        this.$message.error(error.message || '创建支付订单失败，请稍后重试')
      }
    },
    startPaymentPolling() {
      this.stopPaymentPolling()
      if (!this.currentPaymentOrderId || this.paymentInfo.historical) return
      this.paymentPollTimer = setInterval(() => this.refreshPaymentStatus(false), 3000)
    },
    stopPaymentPolling() {
      if (this.paymentPollTimer) clearInterval(this.paymentPollTimer)
      this.paymentPollTimer = null
    },
    async refreshPaymentStatus(showToast) {
      if (!this.currentPaymentOrderId) return
      this.paymentStatusLoading = true
      try {
        const res = await paymentApi.getStatus(this.currentPaymentOrderId)
        this.paymentStatus = res.data || {}
        if (this.paymentStatus.paid || ['PENDING_SHIPMENT', 'SHIPPED', 'COMPLETED'].includes(this.paymentStatus.orderStatus)) {
          this.stopPaymentPolling()
          if (showToast !== false) this.$message.success('支付状态已确认')
          this.closePaymentDialog()
          await this.loadOrders()
        }
      } catch (error) {
        if (showToast !== false) this.$message.error(error.message || '刷新支付状态失败，请稍后重试')
      } finally {
        this.paymentStatusLoading = false
      }
    },
    closePaymentDialog() {
      this.stopPaymentPolling()
      this.paymentDialogVisible = false
      this.currentPaymentOrderId = null
      this.paymentInfo = {}
      this.paymentStatus = {}
    },
    async deleteOrder(id) {
      try {
        await this.$confirm(
          '该订单只会从当前账号的列表中隐藏，对方和管理员仍可查看。',
          '删除订单',
          { type: 'warning' }
        )
        await orderApi.deleteOrder(id)
        this.$message.success('订单已从当前账号隐藏')
        await this.loadOrders()
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '删除订单失败，请稍后重试')
      }
    },
    async confirmReceipt(id) {
      try {
        await orderApi.confirmReceipt(id)
        this.$message.success('已确认收货')
        await this.loadOrders()
      } catch (error) {
        this.$message.error(error.message || '确认收货失败，请稍后重试')
      }
    },
    applyAfterSales(id) {
      this.$router.push({ path: '/after-sales/apply', query: { orderId: id } })
    },
    contactPeer(order) {
      const user = this.$store.state.user
      const peerUserId = user && user.role === 'SELLER' ? order.buyerId : order.sellerId
      if (!peerUserId) {
        this.$message.warning('未找到可联系的用户')
        return
      }
      this.$router.push({ path: '/chat', query: { peerUserId } })
    },
    viewDetail(order) {
      this.currentOrder = order
      this.detailVisible = true
    },
    formatOrderAmount(order, amount) {
      return this.formatLiteralPrice(amount, order && order.paymentCurrencySnapshot)
    },
    formatLiteralPrice(amount, currency) {
      const code = currency || 'CNY'
      return formatPriceDisplay(amount || 0, code, code)
    }
  }
}
</script>

<style scoped>
.orders-page { padding: 20px; }
.product-cell { display: flex; align-items: center; gap: 10px; }
.product-img { width: 56px; height: 56px; object-fit: cover; border-radius: 4px; }
.payment-box { text-align: center; }
.payment-amount { color: #f56c6c; font-size: 18px; font-weight: 700; }
.payment-qrcode { width: 260px; height: 260px; object-fit: contain; background: #fff; }
.payment-hint { color: #909399; line-height: 1.6; }
</style>
