const { request } = require('../../utils/request');

const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日'];

// 预置模板：名称 + 可打卡时间窗
const PRESETS = [
  { name: '早起', windowStart: '06:30', windowEnd: '08:00' },
  { name: '午餐', windowStart: '11:00', windowEnd: '13:00' },
  { name: '晚餐', windowStart: '17:00', windowEnd: '20:00' }
];

Page({
  data: {
    items: [],
    weekLabels: WEEK_LABELS,
    presets: PRESETS,
    showEditor: false,
    editingId: null,
    form: {
      name: '',
      scheduleType: 'DAILY',
      weekdays: [],
      coverImage: '',
      imageRequired: false,
      useWindow: false,
      windowStart: '',
      windowEnd: '',
      startDisplay: '',
      endDisplay: ''
    }
  },

  onShow() {
    getApp().ensureUser().then((user) => {
      if (user.role !== 'CHECKER') {
        wx.showToast({ title: '只有打卡者可管理', icon: 'none' });
        wx.navigateBack();
        return;
      }
      this.load();
    }).catch(() => {});
  },

  load() {
    request({ path: '/api/item', showLoading: true })
      .then((items) => this.setData({ items: items || [] }))
      .catch(() => {});
  },

  blankForm() {
    return {
      name: '',
      scheduleType: 'DAILY',
      weekdays: [],
      coverImage: '',
      imageRequired: false,
      useWindow: false,
      windowStart: '',
      windowEnd: '',
      startDisplay: '',
      endDisplay: ''
    };
  },

  openCreate() {
    this.setData({ showEditor: true, editingId: null, form: this.blankForm() });
  },

  /** 一键套用预置模板 */
  applyPreset(e) {
    const p = PRESETS[e.currentTarget.dataset.index];
    if (!p) {
      return;
    }
    this.setData({
      'form.name': p.name,
      'form.useWindow': true,
      'form.windowStart': p.windowStart,
      'form.windowEnd': p.windowEnd,
      'form.startDisplay': p.windowStart,
      'form.endDisplay': p.windowEnd
    });
  },

  openEdit(e) {
    const item = this.data.items.find((it) => it.id === e.currentTarget.dataset.id);
    if (!item) {
      return;
    }
    const useWindow = !!(item.windowStart && item.windowEnd);
    this.setData({
      showEditor: true,
      editingId: item.id,
      form: {
        name: item.name,
        scheduleType: item.scheduleType,
        weekdays: item.weekdays || [],
        coverImage: item.coverImage || '',
        imageRequired: !!item.imageRequired,
        useWindow,
        windowStart: item.windowStart || '',
        windowEnd: item.windowEnd || '',
        startDisplay: item.windowStart || '',
        endDisplay: item.windowEnd || ''
      }
    });
  },

  closeEditor() {
    this.setData({ showEditor: false });
  },

  onName(e) {
    this.setData({ 'form.name': e.detail.value });
  },

  onType(e) {
    this.setData({ 'form.scheduleType': e.currentTarget.dataset.type });
  },

  toggleWeekday(e) {
    const day = Number(e.currentTarget.dataset.day);
    const list = this.data.form.weekdays.slice();
    const idx = list.indexOf(day);
    if (idx >= 0) {
      list.splice(idx, 1);
    } else {
      list.push(day);
    }
    this.setData({ 'form.weekdays': list.sort((a, b) => a - b) });
  },

  /** 选打卡项配图，压缩后转 base64 */
  chooseCover() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: (res) => {
        const path = res.tempFiles[0].tempFilePath;
        this.compressToBase64(path, 800, 60).then((b64) => {
          this.setData({ 'form.coverImage': b64 });
        });
      }
    });
  },

  removeCover() {
    this.setData({ 'form.coverImage': '' });
  },

  toggleImageRequired() {
    this.setData({ 'form.imageRequired': !this.data.form.imageRequired });
  },

  toggleUseWindow() {
    const on = !this.data.form.useWindow;
    this.setData({
      'form.useWindow': on,
      'form.windowStart': on ? this.data.form.windowStart : '',
      'form.windowEnd': on ? this.data.form.windowEnd : '',
      'form.startDisplay': on ? this.data.form.startDisplay : '',
      'form.endDisplay': on ? this.data.form.endDisplay : ''
    });
  },

  setStart(e) {
    this.setData({ 'form.windowStart': e.detail.value, 'form.startDisplay': e.detail.value });
  },

  setEnd(e) {
    this.setData({ 'form.windowEnd': e.detail.value, 'form.endDisplay': e.detail.value });
  },

  /** 图片压缩 + 转 base64 */
  compressToBase64(path, maxWidth, quality) {
    return new Promise((resolve) => {
      wx.getImageInfo({
        src: path,
        success: (img) => {
          const ratio = Math.min(1, maxWidth / img.width);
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
              // 压缩失败就用原图
              wx.getFileSystemManager().readFile({
                filePath: path,
                encoding: 'base64',
                success: (r) => resolve('data:image/jpeg;base64,' + r.data),
                fail: () => resolve('')
              });
            }
          });
        },
        fail: () => resolve('')
      });
    });
  },

  save() {
    const { form, editingId } = this.data;
    if (!form.name || !form.name.trim()) {
      wx.showToast({ title: '请填写名称', icon: 'none' });
      return;
    }
    if (form.scheduleType === 'WEEKLY' && form.weekdays.length === 0) {
      wx.showToast({ title: '请选择星期', icon: 'none' });
      return;
    }
    if (form.useWindow) {
      if (!form.windowStart || !form.windowEnd) {
        wx.showToast({ title: '请设置完整时间范围', icon: 'none' });
        return;
      }
      if (form.windowStart >= form.windowEnd) {
        wx.showToast({ title: '结束时间需晚于开始时间', icon: 'none' });
        return;
      }
    }
    const payload = {
      name: form.name.trim(),
      scheduleType: form.scheduleType,
      weekdays: form.weekdays,
      coverImage: form.coverImage || null,
      imageRequired: form.imageRequired,
      windowStart: form.useWindow ? form.windowStart : null,
      windowEnd: form.useWindow ? form.windowEnd : null
    };
    const req = editingId
      ? request({ path: '/api/item/' + editingId, method: 'PUT', data: payload, showLoading: true })
      : request({ path: '/api/item', method: 'POST', data: payload, showLoading: true });
    req.then(() => {
      this.setData({ showEditor: false });
      wx.showToast({ title: '已保存', icon: 'success' });
      this.load();
    }).catch(() => {});
  },

  remove(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '删除打卡项',
      content: '删除后不再计入新的一天，历史记录会保留。确定删除？',
      confirmColor: '#E5484D',
      success: (res) => {
        if (!res.confirm) {
          return;
        }
        request({ path: '/api/item/' + id, method: 'DELETE', showLoading: true })
          .then(() => {
            wx.showToast({ title: '已删除', icon: 'success' });
            this.load();
          })
          .catch(() => {});
      }
    });
  },

  stopPropagation() {}
});
