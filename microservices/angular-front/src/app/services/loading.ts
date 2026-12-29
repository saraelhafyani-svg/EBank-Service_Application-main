import { Injectable, computed, signal } from '@angular/core';

/** Counts the running HTTP requests, so parallel calls do not hide the spinner too early. */
@Injectable({ providedIn: 'root' })
export class LoadingService {
  private readonly running = signal(0);
  readonly isLoading = computed(() => this.running() > 0);

  start(): void { this.running.update(n => n + 1); }
  stop(): void { this.running.update(n => Math.max(0, n - 1)); }
}
