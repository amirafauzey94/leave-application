import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { AuthService } from './core/auth.service';
import { authGuard, managerGuard, staffGuard } from './core/auth.guard';

// Alamat kosong atau tak dikenali: hantar ke halaman utama ikut role
const roleHome = () => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() ? auth.homeUrl() : '/login';
};

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./pages/login/login').then((m) => m.Login) },
  {
    path: 'staff',
    canActivate: [staffGuard],
    loadComponent: () =>
      import('./pages/staff-dashboard/staff-dashboard').then((m) => m.StaffDashboard),
  },
  {
    path: 'manager',
    canActivate: [managerGuard],
    loadComponent: () =>
      import('./pages/manager-dashboard/manager-dashboard').then((m) => m.ManagerDashboard),
  },
  {
    path: 'apply',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/apply-leave/apply-leave').then((m) => m.ApplyLeave),
  },
  {
    path: 'leaves/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/view-leave/view-leave').then((m) => m.ViewLeave),
  },
  { path: '', pathMatch: 'full', redirectTo: roleHome },
  { path: '**', redirectTo: roleHome },
];
