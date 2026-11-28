const { request } = require('./utils/request');

App({
  globalData: {
    user: null,
    // 云托管环境与服务名，部署后按需修改
    env: 'prod-d1g469fl7e4a47b2a',
    service: 'springboot-yqei'
  },

  onLaunch() {
    if (!wx.cloud) {
      console.error('当前基础库不支持云开发，请使用 2.23.0 及以上版本');
    } else {
      // 必须初始化，否则 callContainer 无法调用
      wx.cloud.init({
        env: this.globalData.env,
        traceUser: true
      });
    }
    this.login().catch(() => {});
  },

  /** 登录/拉取当前用户，静默失败由页面自行处理 */
  login(extra) {
    return request({
      path: '/api/user/login',
      method: 'POST',
      data: extra || {}
    }).then((user) => {
      this.globalData.user = user;
      return user;
    });
  },

  /** 页面通用守卫：未登录或无角色跳登录页 */
  ensureUser() {
    const user = this.globalData.user;
    if (user && user.role) {
      return Promise.resolve(user);
    }
    return this.login().catch(() => {
      wx.reLaunch({ url: '/pages/login/login' });
      return Promise.reject(new Error('need login'));
    });
  }
});
