import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', guest: true },
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/Register.vue'),
    meta: { title: '注册', guest: true },
  },
  {
    path: '/',
    component: () => import('@/layout/BasicLayout.vue'),
    redirect: '/activities',
    children: [
      // ==================== 学生端 ====================
      {
        path: 'activities',
        name: 'ActivityList',
        component: () => import('@/views/activity/ActivityList.vue'),
        meta: { title: '活动广场' },
      },
      {
        path: 'activities/:id',
        name: 'ActivityDetail',
        component: () => import('@/views/activity/ActivityDetail.vue'),
        meta: { title: '活动详情' },
      },
      {
        path: 'clubs',
        name: 'ClubList',
        component: () => import('@/views/club/ClubList.vue'),
        meta: { title: '社团风采' },
      },
      {
        path: 'clubs/:id',
        name: 'ClubDetail',
        component: () => import('@/views/club/ClubDetail.vue'),
        meta: { title: '社团详情' },
      },
      {
        path: 'notices',
        name: 'NoticeList',
        component: () => import('@/views/notice/NoticeList.vue'),
        meta: { title: '公告通知' },
      },
      {
        // 通知中心：全体角色可见（不设置 roles）
        path: 'notices/center',
        name: 'NoticeCenter',
        component: () => import('@/views/notice/NoticeCenter.vue'),
        meta: { title: '通知中心' },
      },
      {
        path: 'notices/:id',
        name: 'NoticeDetail',
        component: () => import('@/views/notice/NoticeDetail.vue'),
        meta: { title: '公告详情' },
      },
      {
        path: 'my/clubs',
        name: 'MyClubs',
        component: () => import('@/views/my/MyClubs.vue'),
        meta: { title: '我的社团' },
      },
      {
        path: 'my/signups',
        name: 'MySignups',
        component: () => import('@/views/my/MySignups.vue'),
        meta: { title: '我的报名' },
      },
      {
        path: 'my/checkins',
        name: 'MyCheckins',
        component: () => import('@/views/my/MyCheckins.vue'),
        meta: { title: '我的签到' },
      },
      {
        path: 'my/comments',
        name: 'MyComments',
        component: () => import('@/views/my/MyComments.vue'),
        meta: { title: '我的评价' },
      },
      {
        path: 'my/profile',
        name: 'Profile',
        component: () => import('@/views/my/Profile.vue'),
        meta: { title: '个人中心' },
      },

      // ==================== 负责人端 ====================
      {
        path: 'leader/clubs',
        name: 'LeaderClubs',
        component: () => import('@/views/leader/LeaderClubs.vue'),
        meta: { title: '我负责的社团', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/activities',
        name: 'LeaderActivities',
        component: () => import('@/views/leader/LeaderActivities.vue'),
        meta: { title: '我的活动', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/activities/create',
        name: 'ActivityCreate',
        component: () => import('@/views/leader/ActivityForm.vue'),
        meta: { title: '创建活动', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/activities/:id/edit',
        name: 'ActivityEdit',
        component: () => import('@/views/leader/ActivityForm.vue'),
        meta: { title: '编辑活动', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/signups/:id',
        name: 'SignupManage',
        component: () => import('@/views/leader/SignupManage.vue'),
        meta: { title: '报名管理', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/checkin',
        name: 'LeaderCheckin',
        component: () => import('@/views/leader/LeaderCheckin.vue'),
        meta: { title: '签到管理', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/checkin/:id',
        name: 'CheckinManage',
        component: () => import('@/views/leader/CheckinManage.vue'),
        meta: { title: '发起签到', roles: ['LEADER', 'ADMIN'] },
      },
      {
        path: 'leader/statistics',
        name: 'LeaderStatistics',
        component: () => import('@/views/leader/LeaderStatistics.vue'),
        meta: { title: '活动统计', roles: ['LEADER', 'ADMIN'] },
      },

      // ==================== 管理员端 ====================
      {
        path: 'admin/dashboard',
        name: 'Dashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
        meta: { title: '数据看板', roles: ['ADMIN'] },
      },
      {
        path: 'admin/users',
        name: 'UserManage',
        component: () => import('@/views/admin/UserManage.vue'),
        meta: { title: '用户管理', roles: ['ADMIN'] },
      },
      {
        path: 'admin/roles',
        name: 'RoleManage',
        component: () => import('@/views/admin/RoleManage.vue'),
        meta: { title: '角色权限', roles: ['ADMIN'] },
      },
      {
        path: 'admin/clubs',
        name: 'ClubManage',
        component: () => import('@/views/admin/ClubManage.vue'),
        meta: { title: '社团管理', roles: ['ADMIN'] },
      },
      {
        path: 'admin/club-categories',
        name: 'ClubCategoryManage',
        component: () => import('@/views/admin/ClubCategoryManage.vue'),
        meta: { title: '社团类型', roles: ['ADMIN'] },
      },
      {
        path: 'admin/audit',
        name: 'ActivityAudit',
        component: () => import('@/views/admin/ActivityAudit.vue'),
        meta: { title: '活动审核', roles: ['ADMIN'] },
      },
      {
        path: 'admin/activity-categories',
        name: 'ActivityCategoryManage',
        component: () => import('@/views/admin/ActivityCategoryManage.vue'),
        meta: { title: '活动分类', roles: ['ADMIN'] },
      },
      {
        path: 'admin/notices',
        name: 'NoticeManage',
        component: () => import('@/views/admin/NoticeManage.vue'),
        meta: { title: '公告管理', roles: ['ADMIN'] },
      },
      {
        path: 'admin/comments',
        name: 'CommentManage',
        component: () => import('@/views/admin/CommentManage.vue'),
        meta: { title: '评价管理', roles: ['ADMIN'] },
      },
      {
        path: 'admin/logs',
        name: 'OperationLog',
        component: () => import('@/views/admin/OperationLog.vue'),
        meta: { title: '操作日志', roles: ['ADMIN'] },
      },
      {
        path: 'admin/statistics',
        name: 'Statistics',
        component: () => import('@/views/admin/Statistics.vue'),
        meta: { title: '统计分析', roles: ['ADMIN'] },
      },
    ],
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: () => import('@/views/Forbidden.vue'),
    meta: { title: '无权访问', guest: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { title: '页面不存在', guest: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to, from, next) => {
  document.title = to.meta.title
    ? `${to.meta.title} - 高校社团活动发布与报名平台`
    : '高校社团活动发布与报名平台'

  const userStore = useUserStore()

  if (to.meta.guest) {
    // 已登录访问登录/注册页 → 回首页
    if (userStore.isLogin && (to.name === 'Login' || to.name === 'Register')) {
      return next('/activities')
    }
    return next()
  }

  if (!userStore.isLogin) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }

  // 角色校验
  if (to.meta.roles && to.meta.roles.length > 0) {
    const ok = to.meta.roles.some((r) => userStore.roles.includes(r))
    if (!ok) return next('/403')
  }

  next()
})

export default router
