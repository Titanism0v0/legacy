import Vue from 'vue'
import App from './App.vue'
import router from './router'
import store from './store'
import {
  Alert,
  Badge,
  Button,
  Card,
  Carousel,
  CarouselItem,
  Checkbox,
  Col,
  Collapse,
  CollapseItem,
  Descriptions,
  DescriptionsItem,
  Dialog,
  Dropdown,
  DropdownItem,
  DropdownMenu,
  Empty,
  Form,
  FormItem,
  Header,
  Input,
  InputNumber,
  Link,
  Loading,
  Main,
  Menu,
  MenuItem,
  MessageBox,
  Notification,
  Option,
  Pagination,
  Radio,
  RadioButton,
  RadioGroup,
  Rate,
  Row,
  Scrollbar,
  Select,
  Switch,
  TabPane,
  Table,
  TableColumn,
  Tabs,
  Tag,
  Timeline,
  TimelineItem,
  Upload
} from 'element-ui'
import './assets/css/common.css'
import Message from './utils/message' // 引入封装后的 Message
import currencyMixin from './mixins/currencyMixin'

Vue.config.productionTip = false

const elementComponents = [
  Alert, Badge, Button, Card, Carousel, CarouselItem, Checkbox, Col, Collapse,
  CollapseItem, Descriptions, DescriptionsItem, Dialog, Dropdown, DropdownItem,
  DropdownMenu, Empty, Form, FormItem, Header, Input, InputNumber, Link, Main,
  Menu, MenuItem, Option, Pagination, Radio, RadioButton, RadioGroup, Rate, Row,
  Scrollbar, Select, Switch, TabPane, Table, TableColumn, Tabs, Tag, Timeline,
  TimelineItem, Upload
]
elementComponents.forEach(component => Vue.component(component.name, component))
Vue.use(Loading.directive)
Vue.mixin(currencyMixin)

Vue.prototype.$message = Message
Vue.prototype.$msgbox = MessageBox
Vue.prototype.$alert = MessageBox.alert
Vue.prototype.$confirm = MessageBox.confirm
Vue.prototype.$prompt = MessageBox.prompt
Vue.prototype.$notify = Notification
Vue.prototype.$loading = Loading.service

const savedTheme = localStorage.getItem('theme')
const theme = savedTheme === 'light' ? 'light' : 'dark'
document.documentElement.setAttribute('data-theme', theme)
store.dispatch('loadExchangeRates').catch(() => {})

// Broken or expired external images fall back to a project-local asset once.
document.addEventListener('error', event => {
  const target = event.target
  if (target && target.tagName === 'IMG' && target.dataset.fallbackApplied !== 'true') {
    target.dataset.fallbackApplied = 'true'
    target.src = '/placeholder.svg'
  }
}, true)

new Vue({
  router,
  store,
  render: h => h(App)
}).$mount('#app')
