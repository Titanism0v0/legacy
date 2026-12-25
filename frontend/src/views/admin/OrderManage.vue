<template>
  <div class="admin-order-manage">
    <h2>订单管理</h2>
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
      <el-tab-pane label="已完成" name="COMPLETED" />
      <el-tab-pane label="已取消" name="CANCELLED" />
    </el-tabs>

    <el-alert
      title="财务订单不支持全局删除。管理员只能查看记录并通过受审计接口纠正支付状态。"
      type="info"
      :closable="false"
      show-icon
      class="governance-alert"
    />

    <el-table :data="orderList" v-loading="loading" empty-text="暂无订单" style="width: 100%">
      <el-table-column prop="orderNo" label="订单号" min-width="185" show-overflow-tooltip />
      <el-table-column label="商品" min-width="210">
        <template slot-scope="scope">
          <div class="product-cell">
            <img :src="scope.row.productImage || '/placeholder.svg'" alt="商品图片" class="product-img" />
            <span>{{ scope.row.productTitle || '商品信息不可用' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="buyerNickname" label="买家" width="110" />
      <el-table-column prop="sellerNickname" label="商家" width="110" />
      <el-table-column label="订单总额" width="130">
        <template slot-scope="scope">{{ formatOrderAmount(scope.row, scope.row.totalPrice) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="130">
        <template slot-scope="scope">
          <el-tag :type="getStatusType(scope.row.status)">{{ getOrderStatusText(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template slot-scope="scope">
          <el-button type="text" size="small" @click="viewDetail(scope.row)">详情</el-button>
          <el-button type="text" size="small" @click="openPaymentGovernance(scope.row)">支付纠正</el-button>
          <el-button
            v-if="scope.row.status === 'PENDING_AUDIT'"
            type="text"
            size="small"
            @click="audit(scope.row.id, true)"
          >通过</el-button>
          <el-button
            v-if="scope.row.status === 'PENDING_AUDIT'"
            type="text"
            size="small"
            class="danger-action"
            @click="audit(scope.row.id, false)"
          >拒绝</el-button>
          <el-button v-if="canAdvance(scope.row)" type="text" size="small" @click="advanceOrder(scope.row)">推进</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog title="订单详情" :visible.sync="detailDialogVisible" width="760px">
      <el-descriptions v-if="currentOrder" :column="2" border>
        <el-descriptions-item label="订单号">{{ currentOrder.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">{{ getOrderStatusText(currentOrder.status) }}</el-descriptions-item>
        <el-descriptions-item label="买家">{{ currentOrder.buyerNickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="商家">{{ currentOrder.sellerNickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="支付币种">{{ currentOrder.paymentCurrencySnapshot || 'CNY' }}</el-descriptions-item>
        <el-descriptions-item label="计税口径">{{ getTaxModeText(currentOrder.taxModeSnapshot) }}</el-descriptions-item>
        <el-descriptions-item label="订单总额">{{ formatOrderAmount(currentOrder, currentOrder.totalPrice) }}</el-descriptions-item>
        <el-descriptions-item label="退款状态">{{ getRefundStatusText(currentOrder.refundStatus || 'NONE') }}</el-descriptions-item>
        <el-descriptions-item label="收货人">{{ currentOrder.receiverName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentOrder.receiverPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="2">{{ currentOrder.fullAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="isHistorical(currentOrder)" label="历史支付" :span="2">
          历史人工支付记录，相关私有凭证已按数据治理策略清理
        </el-descriptions-item>
      </el-descriptions>
      <span slot="footer"><el-button @click="detailDialogVisible = false">关闭</el-button></span>
    </el-dialog>

    <el-dialog title="支付纠正与审计" :visible.sync="paymentDialogVisible" width="820px">
      <div v-if="paymentDetail">
        <el-descriptions :column="3" border class="readonly-payment">
          <el-descriptions-item label="订单号">{{ currentOrder && currentOrder.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="买家">{{ currentOrder && (currentOrder.buyerNickname || '-') }}</el-descriptions-item>
          <el-descriptions-item label="商家">{{ currentOrder && (currentOrder.sellerNickname || '-') }}</el-descriptions-item>
          <el-descriptions-item label="支付渠道">{{ paymentDetail.channel || '-' }}</el-descriptions-item>
          <el-descriptions-item label="金额">{{ formatPaymentAmount(paymentDetail) }}</el-descriptions-item>
          <el-descriptions-item label="币种">{{ paymentDetail.currency || '-' }}</el-descriptions-item>
        </el-descriptions>

        <el-form :model="paymentAdjustment" label-width="130px" class="adjustment-form">
          <el-form-item label="支付流水状态">
            <el-select v-model="paymentAdjustment.transactionStatus" clearable placeholder="保持不变">
              <el-option v-for="value in transactionStatuses" :key="value" :label="getPaymentStatusText(value)" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="订单支付状态">
            <el-select v-model="paymentAdjustment.orderPaymentStatus" clearable placeholder="保持不变">
              <el-option v-for="value in orderPaymentStatuses" :key="value" :label="getPaymentStatusText(value)" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="退款状态">
            <el-select v-model="paymentAdjustment.refundStatus" clearable placeholder="保持不变">
              <el-option v-for="value in refundStatuses" :key="value" :label="getRefundStatusText(value)" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="网关交易号">
            <el-input v-model="paymentAdjustment.gatewayTradeNo" maxlength="64" />
          </el-form-item>
          <el-form-item label="管理员备注">
            <el-input v-model="paymentAdjustment.adminRemark" type="textarea" :rows="2" maxlength="500" show-word-limit />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="paymentSaving" @click="submitPaymentAdjustment">保存并写入审计</el-button>
          </el-form-item>
        </el-form>

        <h4>修改审计</h4>
        <el-table :data="paymentDetail.audits || []" size="mini" empty-text="暂无审计记录">
          <el-table-column prop="createTime" label="时间" width="170" />
          <el-table-column prop="adminUserId" label="管理员 ID" width="100" />
          <el-table-column prop="beforeJson" label="修改前" show-overflow-tooltip />
          <el-table-column prop="afterJson" label="修改后" show-overflow-tooltip />
        </el-table>
      </div>
      <span slot="footer"><el-button @click="paymentDialogVisible = false">关闭</el-button></span>
    </el-dialog>
  </div>
</template>

<script>
import { formatPriceDisplay } from '@/utils/currency'
import {
  getOrderStatusText,
  getPaymentStatusText,
  getRefundStatusText,
  getTaxModeText
} from '@/utils/displayText'
import { adminPaymentApi, orderApi } from '../../api'

export default {
  name: 'AdminOrderManage',
  data() {
    return {
      activeTab: '',
      orderList: [],
      loading: false,
      detailDialogVisible: false,
      currentOrder: null,
      paymentDialogVisible: false,
      paymentDetail: null,
      paymentSaving: false,
      paymentAdjustment: {
        transactionStatus: null,
        orderPaymentStatus: null,
        refundStatus: null,
        gatewayTradeNo: null,
        adminRemark: null
      },
      transactionStatuses: ['WAIT_BUYER_PAY', 'NOTPAY', 'USERPAYING', 'SUCCESS', 'CLOSED', 'VERIFY_FAILED', 'SUBMITTED', 'PROCESSING', 'MANUAL_REVIEW'],
      orderPaymentStatuses: ['UNPAID', 'PROCESSING', 'SUBMITTED', 'PAID', 'REJECTED', 'CANCELLED', 'REFUND_PENDING'],
      refundStatuses: ['REFUND_PROCESSING', 'REFUND_APPROVED', 'REFUND_REJECTED', 'MANUAL_REVIEW', 'SUCCESS']
    }
  },
  created() {
    this.loadOrders()
  },
  methods: {
    getOrderStatusText,
    getPaymentStatusText,
    getRefundStatusText,
    getTaxModeText,
    async loadOrders() {
      this.loading = true
      try {
        const res = await orderApi.getOrderList({ status: this.activeTab })
        this.orderList = Array.isArray(res.data) ? res.data : []
      } catch (error) {
        this.orderList = []
        this.$message.error(error.message || '订单加载失败，请稍后重试')
      } finally {
        this.loading = false
      }
    },
    viewDetail(order) {
      this.currentOrder = order
      this.detailDialogVisible = true
    },
    async openPaymentGovernance(order) {
      this.currentOrder = order
      try {
        const res = await adminPaymentApi.getByOrder(order.id)
        this.paymentDetail = res.data
        this.paymentAdjustment = {
          transactionStatus: null,
          orderPaymentStatus: null,
          refundStatus: null,
          gatewayTradeNo: res.data.gatewayTradeNo || null,
          adminRemark: res.data.adminRemark || null
        }
        this.paymentDialogVisible = true
      } catch (error) {
        this.$message.error(error.message || '支付详情加载失败，请稍后重试')
      }
    },
    async submitPaymentAdjustment() {
      if (!this.currentOrder) return
      const payload = {
        transactionStatus: this.paymentAdjustment.transactionStatus,
        orderPaymentStatus: this.paymentAdjustment.orderPaymentStatus,
        refundStatus: this.paymentAdjustment.refundStatus,
        gatewayTradeNo: this.paymentAdjustment.gatewayTradeNo,
        adminRemark: this.paymentAdjustment.adminRemark
      }
      this.paymentSaving = true
      try {
        const res = await adminPaymentApi.adjust(this.currentOrder.id, payload)
        this.paymentDetail = res.data
        this.$message.success('支付信息已更新并写入审计')
        await this.loadOrders()
      } catch (error) {
        this.$message.error(error.message || '支付信息更新失败，请稍后重试')
      } finally {
        this.paymentSaving = false
      }
    },
    async audit(orderId, approved) {
      try {
        const { value } = await this.$prompt(
          approved ? '请输入通过备注（可选）' : '请输入拒绝原因',
          approved ? '审核通过' : '审核拒绝',
          { confirmButtonText: '确定', cancelButtonText: '取消' }
        )
        await orderApi.auditOrder({ orderId, action: approved ? 'APPROVE' : 'REJECT', remark: value || '' })
        this.$message.success('审核完成')
        await this.loadOrders()
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '审核失败，请稍后重试')
      }
    },
    getNextStatus(status) {
      return {
        PENDING_SHIPMENT: 'PURCHASING',
        PURCHASING: 'PURCHASED',
        PURCHASED: 'INTL_SHIPPING',
        INTL_SHIPPING: 'CUSTOMS_CLEARANCE',
        CUSTOMS_CLEARANCE: 'WAREHOUSE_INSPECTION',
        WAREHOUSE_INSPECTION: 'DOMESTIC_SHIPPING',
        DOMESTIC_SHIPPING: 'SHIPPED'
      }[status] || ''
    },
    canAdvance(order) {
      return Boolean(order && this.getNextStatus(order.status))
    },
    async advanceOrder(order) {
      const targetStatus = this.getNextStatus(order.status)
      if (!targetStatus) return
      try {
        await this.$confirm(`确认将订单推进到“${getOrderStatusText(targetStatus)}”？`, '履约推进', { type: 'warning' })
        await orderApi.advanceFulfillment({ orderId: order.id, targetStatus })
        this.$message.success('履约状态已更新')
        await this.loadOrders()
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '履约推进失败，请稍后重试')
      }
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
    formatOrderAmount(order, amount) {
      const currency = order && order.paymentCurrencySnapshot ? order.paymentCurrencySnapshot : 'CNY'
      return formatPriceDisplay(amount || 0, currency, currency)
    },
    formatPaymentAmount(detail) {
      const currency = detail && detail.currency ? detail.currency : 'CNY'
      return formatPriceDisplay((detail && detail.amount) || 0, currency, currency)
    }
  }
}
</script>

<style scoped>
.admin-order-manage { padding: 20px; }
.governance-alert { margin-bottom: 16px; }
.product-cell { display: flex; align-items: center; gap: 10px; }
.product-img { width: 42px; height: 42px; object-fit: cover; border-radius: 4px; }
.danger-action { color: var(--danger-color); }
.readonly-payment { margin-bottom: 20px; }
.adjustment-form { margin-top: 20px; max-width: 620px; }
</style>
