import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '@/core/auth/auth.service';
import { BrandMark } from '@/shared/ui/brand-mark/brand-mark';
import { Icon } from '@/shared/ui/icon/icon';
import { IconName } from '@/shared/ui/icon/icon-paths';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

interface AdminNavigationItem {
  label: string;
  icon: IconName;
  route: string;
  /** The dashboard link must only be active on its exact URL. */
  isExactMatch: boolean;
}

const ADMIN_NAVIGATION: readonly AdminNavigationItem[] = [
  { label: 'Tableau de bord', icon: 'grid', route: '/admin', isExactMatch: true },
  { label: 'Utilisateurs', icon: 'users', route: '/admin/users', isExactMatch: false },
  { label: 'Portefeuilles', icon: 'wallet-admin', route: '/admin/wallets', isExactMatch: false },
  { label: 'Transactions', icon: 'swap', route: '/admin/transactions', isExactMatch: false },
];

/** Layout of the back-office: dark green sidebar + routed page. */
@Component({
  selector: 'app-admin-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, BrandMark, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex min-h-screen flex-wrap bg-ground' },
  template: `
    <nav
      aria-label="Navigation administration"
      class="flex max-w-full min-w-0 flex-[1_1_248px] flex-col justify-between gap-8 bg-green-950 px-5 py-7 text-white"
    >
      <div class="flex flex-col gap-8">
        <app-brand-mark variant="admin" />
        <div class="flex flex-col gap-1">
          @for (item of navigationItems; track item.route) {
            <a
              class="nav-item nav-item-admin"
              ariaCurrentWhenActive="page"
              routerLinkActive
              [routerLink]="item.route"
              [routerLinkActiveOptions]="{ exact: item.isExactMatch }"
            >
              <app-icon [name]="item.icon" />
              {{ item.label }}
            </a>
          }
        </div>
      </div>
      <button
        type="button"
        class="nav-item nav-item-admin w-full cursor-pointer"
        (click)="authService.logout()"
      >
        <app-icon name="logout" />
        Déconnexion
      </button>
    </nav>

    <main class="flex min-w-0 flex-[999_1_560px] flex-col p-10">
      <router-outlet />
    </main>
  `,
})
export class AdminShell {
  protected readonly authService = inject(AuthService);
  protected readonly navigationItems = ADMIN_NAVIGATION;
}
