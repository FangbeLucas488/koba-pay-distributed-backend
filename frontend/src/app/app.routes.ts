import { Routes } from '@angular/router';

import { adminGuard, authGuard, guestGuard, homeRedirectGuard } from '@/core/auth/auth.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeRedirectGuard], children: [] },
  {
    path: 'login',
    title: 'Connexion',
    canActivate: [guestGuard],
    loadComponent: () => import('@/features/auth/login/login').then((module) => module.Login),
  },
  {
    path: 'register',
    title: 'Inscription',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('@/features/auth/register/register').then((module) => module.Register),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () =>
      import('@/layouts/client-shell/client-shell').then((module) => module.ClientShell),
    children: [
      {
        path: 'wallet',
        title: 'Portefeuille',
        loadComponent: () =>
          import('@/features/client/my-wallet/my-wallet').then((module) => module.MyWallet),
      },
      {
        path: 'transfer',
        loadComponent: () => import('@/features/client/transfer/transfer').then((m) => m.Transfer),
      },
      {
        path: 'operation',
        title: 'Dépôt / Retrait',
        loadComponent: () =>
          import('@/features/client/operation/operation').then((module) => module.Operation),
      },
      {
        path: 'transactions',
        loadComponent: () =>
          import('./features/client/my-transactions/my-transactions').then((m) => m.MyTransactions),
      },
    ],
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () =>
      import('@/layouts/admin-shell/admin-shell').then((module) => module.AdminShell),
    children: [
      {
        path: '',
        title: 'Tableau de bord',
        loadComponent: () =>
          import('@/features/admin/dashboard/admin-dashboard').then(
            (module) => module.AdminDashboard,
          ),
      },
      {
        path: 'users',
        title: 'Utilisateurs',
        loadComponent: () =>
          import('@/features/admin/users/admin-users').then((module) => module.AdminUsers),
      },
      {
        path: 'users/new',
        title: 'Nouvel utilisateur',
        loadComponent: () =>
          import('@/features/admin/user-form/admin-user-form').then(
            (module) => module.AdminUserForm,
          ),
      },
      {
        path: 'users/:id',
        title: 'Utilisateur',
        loadComponent: () =>
          import('@/features/admin/user-form/admin-user-form').then(
            (module) => module.AdminUserForm,
          ),
      },
      {
        path: 'wallets',
        title: 'Portefeuilles',
        loadComponent: () =>
          import('@/features/admin/wallets/admin-wallets').then((module) => module.AdminWallets),
      },
      {
        path: 'transactions',
        title: 'Transactions',
        loadComponent: () =>
          import('@/features/admin/transactions/admin-transactions').then(
            (module) => module.AdminTransactions,
          ),
      },
      {
        path: 'transactions/new',
        title: 'Nouvelle transaction',
        loadComponent: () =>
          import('@/features/admin/transaction-form/admin-transaction-form').then(
            (module) => module.AdminTransactionForm,
          ),
      },
      {
        path: 'transactions/:id',
        title: 'Détail de la transaction',
        loadComponent: () =>
          import('@/features/admin/transaction-form/admin-transaction-form').then(
            (module) => module.AdminTransactionForm,
          ),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
