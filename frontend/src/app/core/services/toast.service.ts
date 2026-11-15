import { Injectable, signal } from '@angular/core';

export type ToastKind = 'success' | 'error' | 'info';

export interface Toast {
  readonly id: number;
  readonly kind: ToastKind;
  readonly title: string;
  readonly message: string | null;
  readonly durationMs: number;
}

export interface ToastOptions {
  /** Overrides the default display time. */
  durationMs?: number;
}

const MAX_VISIBLE_TOASTS = 4;

/** Errors stay longer on screen: the user needs time to read what went wrong. */
const DEFAULT_DURATION_MS: Readonly<Record<ToastKind, number>> = {
  success: 4500,
  info: 4500,
  error: 7000,
};

/** App-wide flash messages. Call it from any component or service. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  private readonly toastList = signal<readonly Toast[]>([]);

  readonly toasts = this.toastList.asReadonly();

  success(title: string, message?: string, options?: ToastOptions): void {
    this.push('success', title, message, options);
  }

  error(title: string, message?: string, options?: ToastOptions): void {
    this.push('error', title, message, options);
  }

  info(title: string, message?: string, options?: ToastOptions): void {
    this.push('info', title, message, options);
  }

  dismiss(id: number): void {
    this.toastList.update((list) => list.filter((toast) => toast.id !== id));
  }

  clear(): void {
    this.toastList.set([]);
  }

  private push(kind: ToastKind, title: string, message?: string, options?: ToastOptions): void {
    const toast: Toast = {
      id: this.nextId++,
      kind,
      title,
      message: message ?? null,
      durationMs: options?.durationMs ?? DEFAULT_DURATION_MS[kind],
    };
    // Keep only the most recent toasts so the screen never fills up.
    this.toastList.update((list) => [...list, toast].slice(-MAX_VISIBLE_TOASTS));
  }
}
