const { request, fmtDate } = require('../../utils/request');

Page({
  data: {
    user: null,
    isChecker: false,
    partnerName: '',
    today: '',
    todayText: '',
    // 打卡者视角
    items: [],
    recordMap: {},
    doneCount: 0,
    // 监管者视角
    partnerItems: [],
    partnerRecordMap: {},
    partnerDone: 0,
    partnerDue: 0,
    loading: true,
    // 打卡弹层
    showCheck: false,
    checkItemId: null,
    checkItemName: '',
    checkItemImageRequired: false,
    checkNote: '',
    checkImage: ''
  },

  onShow() {
    const app = getApp();
    app.login().then((user) => {
      if (!user.role) {
        wx.reLaunch({ url: '/pages/login/login' });
        return;
      }
      // 监管者没绑定打卡者时无事可做，去绑定页
      if (user.role === 'SUPERVISOR' && user.bindStatus !== 'ACTIVE') {
        wx.reLaunch({ url: '/pages/bind/bind' });
        return;
      }
      const today = fmtDate(new Date());
      const now = new Date();
      const weekNames = ['日', '一', '二', '三', '四', '五', '六'];
      this.setData({
        user,
        isChecker: user.role === 'CHECKER',
        partnerName: user.partnerNickname || '对方',
        today,
        todayText: `${now.getMonth() + 1}月${now.getDate()}日 周${weekNames[now.getDay()]}`
      });
      this.load();
    }).catch(() => {});
  },

  load() {
    this.setData({ loading: true });
    const done = () => this.setData({ loading: false });
    if (this.data.isChecker) {
      Promise.all([
        request({ path: '/api/item' }),
        request({ path: '/api/check/day?date=' + this.data.today })
      ]).then(([items, records]) => {
        const recordMap = {};
        (records || []).forEach((r) => {
          recordMap[r.itemId] = r;
        });
        const list = (items || []).map((it) => ({
          ...it,
          record: recordMap[it.id] || null,
          dueToday: this.isDueToday(it),
          inWindow: this.isInWindow(it),
          windowText: it.windowStart ? `${it.windowStart}-${it.windowEnd}` : ''
        }));
        this.setData({
          items: list,
          recordMap,
          doneCount: (records || []).length
        });
        done();
      }).catch(done);
    } else {
      const partner = this.data.user.partnerOpenid;
      Promise.all([
        request({ path: '/api/item?target=' + partner }),
        request({ path: '/api/check/day?date=' + this.data.today + '&target=' + partner })
      ]).then(([items, records]) => {
        const recordMap = {};
        (records || []).forEach((r) => {
          recordMap[r.itemId] = r;
        });
        const list = (items || []).map((it) => ({
          ...it,
          record: recordMap[it.id] || null
        }));
        this.setData({
          partnerItems: list,
          partnerRecordMap: recordMap,
          partnerDone: (records || []).length,
          partnerDue: list.length
        });
        done();
      }).catch(done);
    }
  },

  isDueToday(item) {
    if (item.scheduleType === 'DAILY') {
      return true;
    }
    const weekday = new Date().getDay() || 7;
    return (item.weekdays || []).indexOf(weekday) >= 0;
  },

  /** 当前时间是否在打卡时间窗内 */
  isInWindow(item) {
    if (!item.windowStart || !item.windowEnd) {
      return true;
    }
    const now = new Date();
    const p = (n) => (n < 10 ? '0' + n : '' + n);
    const cur = `${p(now.getHours())}:${p(now.getMinutes())}`;
    return cur >= item.windowStart && cur <= item.windowEnd;
  },

  tapItem(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.data.items.find((it) => it.id === id);
    if (!item) {
      return;
    }
    if (item.record && item.record.type === 'CHECK') {
      wx.showToast({ title: '今天已经打卡了', icon: 'none' });
      return;
    }
    if (!item.inWindow) {
      wx.showToast({ title: `可打卡时间 ${item.windowText}`, icon: 'none' });
      return;
    }
    if (!item.dueToday) {
      wx.showModal({
        title: '今天不需要打卡',
        content: `「${item.name}」今天不在打卡计划内，要补打吗？`,
        confirmText: '仍然打卡',
        success: (res) => {
          if (res.confirm) {
            this.doCheck(id);
          }
        }
      });
      return;
    }
    this.doCheck(id);
  },

  /** 打开打卡弹层 */
  doCheck(itemId) {
    const item = this.data.items.find((it) => it.id === itemId);
    this.setData({
      showCheck: true,
      checkItemId: itemId,
      checkItemName: item ? item.name : '',
      checkItemImageRequired: !!(item && item.imageRequired),
      checkNote: '',
      checkImage: ''
    });
  },

  closeCheck() {
    this.setData({ showCheck: false });
  },

  onCheckNote(e) {
    this.setData({ checkNote: e.detail.value });
  },

  chooseCheckImage() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: (res) => {
        const path = res.tempFiles[0].tempFilePath;
        this.compressToBase64(path, 800, 60).then((b64) => {
          this.setData({ checkImage: b64 });
        });
      }
    });
  },

  removeCheckImage() {
    this.setData({ checkImage: '' });
  },

  compressToBase64(path, maxWidth, quality) {
    return new Promise((resolve) => {
      wx.compressImage({
        src: path,
        quality,
        success: (c) => {
          wx.getFileSystemManager().readFile({
            filePath: c.tempFilePath,
            encoding: 'base64',
            success: (r) => resolve('data:image/jpeg;base64,' + r.data),
            fail: () => resolve('')
          });
        },
        fail: () => {
          wx.getFileSystemManager().readFile({
            filePath: path,
            encoding: 'base64',
            success: (r) => resolve('data:image/jpeg;base64,' + r.data),
            fail: () => resolve('')
          });
        }
      });
    });
  },

  submitCheck() {
    const { checkItemId, checkNote, checkImage, checkItemImageRequired } = this.data;
    if (checkItemImageRequired && !checkImage) {
      wx.showToast({ title: '该打卡项需要上传图片', icon: 'none' });
      return;
    }
    request({
      path: '/api/check',
      method: 'POST',
      data: { itemId: checkItemId, note: checkNote || '', image: checkImage || null },
      showLoading: true
    }).then(() => {
      this.setData({ showCheck: false });
      wx.showToast({ title: '打卡成功', icon: 'success' });
      this.load();
    }).catch(() => {});
  },

  stopPropagation() {},

  goMakeup() {
    wx.switchTab({ url: '/pages/calendar/calendar' });
  },

  goItems() {
    wx.navigateTo({ url: '/pages/items/items' });
  },

  goBind() {
    wx.navigateTo({ url: '/pages/bind/bind' });
  },

  onPullDownRefresh() {
    this.load();
    setTimeout(() => wx.stopPullDownRefresh(), 500);
  }
});
