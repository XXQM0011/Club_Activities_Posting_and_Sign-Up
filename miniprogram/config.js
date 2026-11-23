/**
 * 小程序全局配置
 * 说明：微信开发者工具需勾选「不校验合法域名」，或在小程序后台配置
 *       request 合法域名 https://your-domain.com
 */

// 开发环境：本地后端已开启 CORS，直接连 8088
// 如果你的微信开发者工具无法访问 127.0.0.1，可改为本机局域网 IP，如 http://192.168.1.10:8088
const BASE_URL = 'http://127.0.0.1:8088'

module.exports = {
  BASE_URL,
  API_PREFIX: '/api',
}
