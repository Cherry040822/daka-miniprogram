/** 云托管调用封装，统一处理返回码与错误提示 */
function request({ path, method = 'GET', data = {}, showLoading = false }) {
  const app = getApp();
  const env = (app && app.globalData.env) || '';
  const service = (app && app.globalData.service) || '';

  if (showLoading) {
    wx.showLoading({ title: '加载中', mask: true });
  }

  return new Promise((resolve, reject) => {
    wx.cloud.callContainer({
      config: { env },
      path,
      method,
      header: {
        'X-WX-SERVICE': service,
        'content-type': 'application/json'
      },
      data,
      success(res) {
        const body = res.data || {};
        if (body.code === 0 || body.code === undefined) {
          resolve(body.data);
        } else if (body.code === 401) {
          getApp().globalData.user = null;
          wx.reLaunch({ url: '/pages/login/login' });
          reject(new Error(body.msg || '未登录'));
        } else {
          wx.showToast({ title: body.msg || '操作失败', icon: 'none' });
          reject(new Error(body.msg || '操作失败'));
        }
      },
      fail(err) {
        wx.showToast({ title: '网络异常，请稍后重试', icon: 'none' });
        reject(err);
      },
      complete() {
        if (showLoading) {
          wx.hideLoading();
        }
      }
    });
  });
}

/** 日期工具 */
function fmtDate(d) {
  const date = d || new Date();
  const p = (n) => (n < 10 ? '0' + n : '' + n);
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}-${p(date.getDate())}`;
}

function fmtMonth(d) {
  const date = d || new Date();
  const p = (n) => (n < 10 ? '0' + n : '' + n);
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}`;
}

module.exports = { request, fmtDate, fmtMonth };
