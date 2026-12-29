import { Routes } from '@angular/router';
import { Login } from './pages/login';
import { Accounts } from './pages/accounts';
import { Customers } from './pages/customers';
import { ClientCredits } from './pages/client-credits';
import { AdvisorCredits } from './pages/advisor-credits';
import { Chat } from './pages/chat';
import { loggedIn, withRole } from './guards';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: 'accounts', component: Accounts, canActivate: [loggedIn] },
  { path: 'customers', component: Customers, canActivate: [withRole('ADVISOR')] },
  { path: 'credits', component: ClientCredits, canActivate: [withRole('CLIENT')] },
  { path: 'advisor', component: AdvisorCredits, canActivate: [withRole('ADVISOR')] },
  { path: 'chat', component: Chat, canActivate: [withRole('ADVISOR')] },
  { path: '**', redirectTo: 'accounts' }
];
