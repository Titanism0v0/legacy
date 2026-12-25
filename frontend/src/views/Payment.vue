<template>
  <div class="payment-page">
    <div class="payment-container" v-loading="loading">
      <h2>订单支付</h2>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="订单号">{{ orderNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="支付金额">
          <span class="amount">{{ formatPrice(amount, currency) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="支付状态">
          {{ getPaymentStatusText(paymentStatus.txnStatus || paymentInfo.txnStatus || paymentInfo.status) }}
        </el-descriptions-item>
      </el-descriptions>

      <el-alert
        v-if="paymentInfo.historical"
        title="历史人工支付记录，相关私有凭证已按数据治理策略清理"
        type="info"
        :closable="false"
        show-icon
      />
      <template v-else>
        <p class="tip">{{ paymentInfo.paymentTip || '请扫描动态二维码完成支付' }}</p>
        <div v-if="qrCodeImage" class="qrcode-wrap">
          <img :src="qrCodeImage" alt="支付二维码" class="qrcode-image" />
        </div>
        <el-empty v-else description="暂未获取到支付二维码" :image-size="90" />
        <p class="polling-hint">页面会自动查询支付状态，本地回调不可达时请在付款后保持页面打开数秒。</p>
      </template>

      <div class="payment-actions">
        <el-button
          v-if="!paymentInfo.historical"
          type="primary"
          :loading="statusLoading"
          @click="refreshStatus(true)"
        >刷新支付状态</el-button>
        <el-button @click="goBack">返回</el-button>
      </div>
    </div>
  </div>
</template>

<script>
import { paymentApi } from '../api'
import { formatPriceDisplay } from '@/utils/currency'
import { getPaymentStatusText } from '@/utils/displayText'

export default {
  name: 'PaymentPage',
  data() {
    return {
      orderId: null,
      orderNo: '',
      amount: 0,
      currency: 'CNY',
      qrCodeImage: '',
      paymentInfo: {},
      paymentStatus: {},
      loading: false,
      statusLoading: false,
      pollTimer: null
    }
  },
  created() {
    const { orderId, orderNo, amount } = this.$route.query
    this.orderId = orderId ? parseInt(orderId, 10) : null
    this.orderNo = orderNo || ''
    this.amount = amount ? parseFloat(amount) : 0
    if (this.orderId) this.loadOrderInfo()
  },
  beforeDestroy() {
    this.stopPolling()
  },
  methods: {
    getPaymentStatusText,
    async loadOrderInfo() {
      this.loading = true
      try {
        const res = await paymentApi.prepay(this.orderId)
        const data = res.data || {}
        this.paymentInfo = data
        this.orderNo = data.orderNo || this.orderNo
        this.amount = data.amount || this.amount
        this.currency = data.currency || 'CNY'
        this.qrCodeImage = data.qrCodeImage || ''
        this.paymentStatus = { txnStatus: data.txnStatus || data.status, orderStatus: 'PAYMENT_PROCESSING' }
        this.startPolling()
      } catch (error) {
        this.$message.error(error.message || '支付信息加载失败，请稍后重试')
      } finally {
        this.loading = false
      }
    },
    startPolling() {
      this.stopPolling()
      if (!this.orderId || this.paymentInfo.historical) return
      this.pollTimer = setInterval(() => this.refreshStatus(false), 3000)
    },
    stopPolling() {
      if (this.pollTimer) clearInterval(this.pollTimer)
      this.pollTimer = null
    },
    async refreshStatus(showToast) {
      if (!this.orderId) return
      this.statusLoading = true
      try {
        const res = await paymentApi.getStatus(this.orderId)
        this.paymentStatus = res.data || {}
        if (this.paymentStatus.paid || ['PENDING_SHIPMENT', 'SHIPPED', 'COMPLETED'].includes(this.paymentStatus.orderStatus)) {
          this.stopPolling()
          if (showToast !== false) this.$message.success('支付状态已确认')
          this.$router.push('/orders')
        }
      } catch (error) {
        if (showToast !== false) this.$message.error(error.message || '刷新支付状态失败，请稍后重试')
      } finally {
        this.statusLoading = false
      }
    },
    goBack() {
      this.stopPolling()
      this.$router.go(-1)
    },
    formatPrice(amount, currency) {
      const code = currency || 'CNY'
      return formatPriceDisplay(amount || 0, code, code)
    }
  }
}
</script>

<style scoped>
.payment-page { min-height: 100vh; display: flex; justify-content: center; align-items: center; padding: 24px; }
.payment-container { width: 100%; max-width: 560px; padding: 32px; border-radius: 8px; background: var(--bg-color); box-shadow: 0 4px 20px rgba(0, 0, 0, .08); }
.amount { color: #f56c6c; font-size: 18px; font-weight: 700; }
.tip, .polling-hint { margin: 20px 0; text-align: center; line-height: 1.6; }
.polling-hint { color: #909399; }
.qrcode-wrap { text-align: center; }
.qrcode-image { width: 300px; height: 300px; object-fit: contain; background: #fff; }
.payment-actions { margin-top: 24px; text-align: center; }
</style>
