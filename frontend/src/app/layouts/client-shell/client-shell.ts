import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { IsActiveMatchOptions, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '@/core/auth/auth.service';
import { BrandMark } from '@/shared/ui/brand-mark/brand-mark';
import { Icon } from '@/shared/ui/icon/icon';
import { IconName } from '@/shared/ui/icon/icon-paths';

interface ClientNavigationItem {
  label: string;
  icon: IconName;
  /** `null` for entries without a screen in the current design. */
  route: string | null;
  queryParams?: Record<string, string>;
  fragment?: string;
  activeOptions: IsActiveMatchOptions;
}

const BASE_MATCH: IsActiveMatchOptions = {
  paths: 'exact',
  queryParams: 'ignored',
  fragment: 'ignored',
  matrixParams: 'ignored',
};

const CLIENT_NAVIGATION: readonly ClientNavigationItem[] = [
  {
    label: 'Portefeuille',
    icon: 'wallet',
    route: '/wallet',
    activeOptions: { ...BASE_MATCH, fragment: 'exact' },
  },
  {
    label: 'Dépôt',
    icon: 'arrow-down',
    route: '/operation',
    queryParams: { mode: 'deposit' },
    activeOptions: { ...BASE_MATCH, queryParams: 'subset' },
  },
  {
    label: 'Retrait',
    icon: 'arrow-up',
    route: '/operation',
    queryParams: { mode: 'withdrawal' },
    activeOptions: { ...BASE_MATCH, queryParams: 'subset' },
  },
  {
    label: 'Historique',
    icon: 'history',
    route: '/transactions',
    activeOptions: { ...BASE_MATCH, fragment: 'exact' },
  },
  {
    label: 'Transfert',
    icon: 'swap',
    route: '/transfer',
    activeOptions: { ...BASE_MATCH, fragment: 'exact' },
  },
];

/** Layout of the client area: white sidebar + routed page. */
@Component({
  selector: 'app-client-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, BrandMark, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex min-h-screen flex-wrap bg-ground' },
  template: `
    <nav
      aria-label="Navigation principale"
      class="flex max-w-full min-w-0 flex-[1_1_248px] flex-col justify-between gap-8 bg-green-950 px-5 py-7 text-white"
    >
      <div class="flex flex-col gap-8">
        <app-brand-mark variant="client" />
        <div class="flex flex-col gap-1">
          @for (item of navigationItems; track item.label) {
            @if (item.route) {
              <a
                class="nav-item nav-item-admin"
                ariaCurrentWhenActive="page"
                routerLinkActive
                [routerLink]="item.route"
                [queryParams]="item.queryParams"
                [fragment]="item.fragment"
                [routerLinkActiveOptions]="item.activeOptions"
              >
                <app-icon [name]="item.icon" />
                {{ item.label }}
              </a>
            } @else {
              <a class="nav-item nav-item-client" href="#" (click)="$event.preventDefault()">
                <app-icon [name]="item.icon" />
                {{ item.label }}
              </a>
            }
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
export class ClientShell {
  protected readonly authService = inject(AuthService);
  protected readonly navigationItems = CLIENT_NAVIGATION;
}
