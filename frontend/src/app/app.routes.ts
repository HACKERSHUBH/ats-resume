import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./pages/home.component').then(m => m.HomeComponent), title: 'ATS Resume Pro' },
  { path: 'score', loadComponent: () => import('./pages/score.component').then(m => m.ScoreComponent), title: 'ATS Score Checker' },
  { path: 'tailor', loadComponent: () => import('./pages/tailor.component').then(m => m.TailorComponent), title: 'Tailor Resume' },
  { path: 'builder', loadComponent: () => import('./pages/builder.component').then(m => m.BuilderComponent), title: 'Resume Builder' },
  { path: '**', redirectTo: '' }
];
