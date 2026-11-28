const { request } = require('../../utils/request');

const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日'];

Page({
  data: {
    items: [],
    weekLabels: WEEK_LABELS,
    showEditor: false,
    editingId: null,
    form: { name: '', scheduleType: 'DAILY', weekdays: [] }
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

  openCreate() {
    this.setData({
      showEditor: true,
      editingId: null,
      form: { name: '', scheduleType: 'DAILY', weekdays: [] }
    });
  },

  openEdit(e) {
    const item = this.data.items.find((it) => it.id === e.currentTarget.dataset.id);
    if (!item) {
      return;
    }
    this.setData({
      showEditor: true,
      editingId: item.id,
      form: {
        name: item.name,
        scheduleType: item.scheduleType,
        weekdays: item.weekdays || []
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
    const payload = {
      name: form.name.trim(),
      scheduleType: form.scheduleType,
      weekdays: form.weekdays
    };
    const req = editingId
      ? request({ path: '/api/item/' + editingId, method: 'PUT', data: payload, showLoading: true })
      : request({ path: '/api/item', method: 'POST', data: payload, showLoading: true });
    req.then(() => {
      this.setData({ showEditor: false });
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
