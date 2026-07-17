const { defineConfig } = require('@vue/cli-service')

module.exports = defineConfig({
  transpileDependencies: true,
  configureWebpack: {
    optimization: {
      splitChunks: {
        chunks: 'all',
        cacheGroups: {
          elementUI: {
            name: 'element-ui',
            test: /[\\/]node_modules[\\/]element-ui[\\/]/,
            priority: 40,
            enforce: true
          },
          echarts: {
            name: 'echarts',
            test: /[\\/]node_modules[\\/](?:echarts|zrender)[\\/]/,
            priority: 30,
            chunks: 'async',
            enforce: true
          },
          chartjs: {
            name: 'chartjs',
            test: /[\\/]node_modules[\\/]chart\.js[\\/]/,
            priority: 30,
            chunks: 'async',
            enforce: true
          },
          vendors: {
            name: 'vendors',
            test: /[\\/]node_modules[\\/]/,
            priority: 10,
            reuseExistingChunk: true
          }
        }
      }
    }
  },
  devServer: {
    host: '0.0.0.0',
    port: 8081,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
