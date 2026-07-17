export const ORDER_STATUS_TEXT = Object.freeze({
  PENDING_PAYMENT: '待付款',
  PAYMENT_PROCESSING: '支付处理中',
  PENDING_AUDIT: '待审核',
  PENDING_SHIPMENT: '待发货',
  PURCHASING: '采购中',
  PURCHASED: '已采购',
  INTL_SHIPPING: '跨境运输中',
  CUSTOMS_CLEARANCE: '清关中',
  WAREHOUSE_INSPECTION: '仓库验货',
  DOMESTIC_SHIPPING: '国内配送中',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
})

export const PAYMENT_STATUS_TEXT = Object.freeze({
  UNPAID: '未支付',
  PROCESSING: '支付处理中',
  SUBMITTED: '已提交',
  PAID: '已支付',
  REJECTED: '已拒绝',
  CANCELLED: '已取消',
  REFUND_PENDING: '退款处理中',
  WAIT_BUYER_PAY: '等待买家付款',
  NOTPAY: '等待支付',
  USERPAYING: '用户支付中',
  SUCCESS: '支付成功',
  CLOSED: '已关闭',
  VERIFY_FAILED: '支付验证失败',
  MANUAL_REVIEW: '人工复核'
})

export const REFUND_STATUS_TEXT = Object.freeze({
  NONE: '无退款',
  REFUND_PROCESSING: '退款处理中',
  REFUND_APPROVED: '退款已通过',
  REFUND_REJECTED: '退款已拒绝',
  REFUND_PENDING: '等待退款',
  MANUAL_REVIEW: '人工复核',
  SUCCESS: '退款成功'
})

export const CUSTOMS_STATUS_TEXT = Object.freeze({
  PENDING_DECLARATION: '待申报',
  DECLARING: '申报中',
  UNDER_REVIEW: '海关审核中',
  CLEARED: '已清关',
  RELEASED: '已放行',
  REJECTED: '申报被拒',
  PENDING: '待处理'
})

export const AUDIT_STATUS_TEXT = Object.freeze({
  UNSUBMITTED: '未提交',
  PENDING: '待审核',
  APPROVED: '审核通过',
  REJECTED: '审核拒绝',
  REVIEW_REQUIRED: '需要人工复核'
})

export const ROLE_TEXT = Object.freeze({
  USER: '买家',
  BUYER: '买家',
  SELLER: '商家',
  ADMIN: '管理员'
})

export const TAX_MODE_TEXT = Object.freeze({
  CBEC_PREFERENTIAL: '跨境零售进口优惠口径',
  GENERAL_TRADE: '一般贸易估算口径'
})

function display(map, value) {
  if (value === null || value === undefined || String(value).trim() === '') return '-'
  return map[String(value).trim().toUpperCase()] || '未知状态'
}

export const getOrderStatusText = value => display(ORDER_STATUS_TEXT, value)
export const getPaymentStatusText = value => display(PAYMENT_STATUS_TEXT, value)
export const getRefundStatusText = value => display(REFUND_STATUS_TEXT, value)
export const getCustomsStatusText = value => display(CUSTOMS_STATUS_TEXT, value)
export const getAuditStatusText = value => display(AUDIT_STATUS_TEXT, value)
export const getRoleText = value => display(ROLE_TEXT, value)
export const getTaxModeText = value => display(TAX_MODE_TEXT, value)
