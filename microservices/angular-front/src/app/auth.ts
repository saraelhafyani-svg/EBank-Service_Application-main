import { Injectable, computed, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { KEYCLOAK_TOKEN } from './config';

interface TokenResponse { access_token: string; refresh_token?: string; }

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly token = signal<string | null>(this.read('token'));
  private refreshToken = this.read('refresh');
  private timer?: ReturnType<typeof setTimeout>;
  readonly claims = computed(() => this.decode(this.token()));
  readonly loggedIn = computed(() => {
    const c = this.claims();
    return !!c && c.exp * 1000 > Date.now();
  });
  readonly username = computed(() => this.claims()?.preferred_username ?? '');
  readonly roles = computed<string[]>(() => this.claims()?.realm_access?.roles ?? []);

  constructor(private http: HttpClient) { this.scheduleRefresh(); }

  get accessToken(): string | null { return this.loggedIn() ? this.token() : null; }
  hasRole(role: string): boolean { return this.roles().includes(role); }

  async login(username: string, password: string): Promise<void> {
    this.store(await this.request({ grant_type: 'password', username, password }));
  }

  logout(): void {
    clearTimeout(this.timer);
    this.token.set(null);
    this.refreshToken = null;
    try {
      sessionStorage.removeItem('token');
      sessionStorage.removeItem('refresh');
    } catch { /* storage unavailable */ }
  }

  private request(params: Record<string, string>): Promise<TokenResponse> {
    const body = new URLSearchParams({ client_id: 'ebank-angular', ...params });
    return firstValueFrom(this.http.post<TokenResponse>(KEYCLOAK_TOKEN, body.toString(),
      { headers: new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' }) }));
  }

  private store(res: TokenResponse): void {
    this.token.set(res.access_token);
    this.refreshToken = res.refresh_token ?? null;
    try {
      sessionStorage.setItem('token', res.access_token);
      if (this.refreshToken) sessionStorage.setItem('refresh', this.refreshToken);
      else sessionStorage.removeItem('refresh');
    } catch { /* storage unavailable */ }
    this.scheduleRefresh();
  }

  // Keycloak access tokens last 5 minutes: renew them 30 seconds before the end
  private scheduleRefresh(): void {
    clearTimeout(this.timer);
    const claims = this.claims();
    if (!claims || !this.refreshToken) return;
    this.timer = setTimeout(() => this.refresh(), Math.max(0, claims.exp * 1000 - Date.now() - 30_000));
  }

  private async refresh(): Promise<void> {
    if (!this.refreshToken) return;
    try {
      this.store(await this.request({ grant_type: 'refresh_token', refresh_token: this.refreshToken }));
    } catch {
      this.logout();
    }
  }

  private read(key: string): string | null {
    try { return sessionStorage.getItem(key); } catch { return null; }
  }

  private decode(token: string | null): any {
    if (!token) return null;
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(atob(payload));
    } catch { return null; }
  }
}
