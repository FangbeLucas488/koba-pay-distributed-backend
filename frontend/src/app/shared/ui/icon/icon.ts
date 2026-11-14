import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { NgIcon, provideIcons } from '@ng-icons/core';
import {
  lucideArrowDown,
  lucideArrowLeftRight,
  lucideArrowUp,
  lucideBell,
  lucideEye,
  lucideEyeOff,
  lucideHistory,
  lucideLayoutGrid,
  lucideLogOut,
  lucidePencil,
  lucidePlus,
  lucideSearch,
  lucideTrash2,
  lucideTriangleAlert,
  lucideUndo2,
  lucideUser,
  lucideUsers,
  lucideWallet,
  lucideWalletCards,
} from '@ng-icons/lucide';

const ICON_MAP = {
  plus: 'lucidePlus',
  eye: 'lucideEye',
  'eye-off': 'lucideEyeOff',
  trash: 'lucideTrash2',
  'alert-triangle': 'lucideTriangleAlert',
  undo: 'lucideUndo2',
  search: 'lucideSearch',
  wallet: 'lucideWallet',
  'wallet-admin': 'lucideWalletCards',
  'arrow-down': 'lucideArrowDown',
  'arrow-up': 'lucideArrowUp',
  bell: 'lucideBell',
  grid: 'lucideLayoutGrid',
  history: 'lucideHistory',
  logout: 'lucideLogOut',
  pencil: 'lucidePencil',
  swap: 'lucideArrowLeftRight',
  user: 'lucideUser',
  users: 'lucideUsers',
} as const;

export type IconName = keyof typeof ICON_MAP;

@Component({
  selector: 'app-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NgIcon],
  viewProviders: [
    provideIcons({
      lucideArrowDown,
      lucideArrowLeftRight,
      lucideArrowUp,
      lucideBell,
      lucideEye,
      lucideEyeOff,
      lucideHistory,
      lucideLayoutGrid,
      lucideLogOut,
      lucidePencil,
      lucidePlus,
      lucideSearch,
      lucideTrash2,
      lucideTriangleAlert,
      lucideUndo2,
      lucideUser,
      lucideUsers,
      lucideWallet,
      lucideWalletCards,
    }),
  ],
  template: `<ng-icon
    [name]="iconName()"
    [size]="size().toString()"
    [strokeWidth]="strokeWidth()"
  />`,
  styles: `
    :host {
      display: inline-flex;
      line-height: 0;
    }
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input<number>(20);
  readonly strokeWidth = input<number>(1.8);

  protected readonly iconName = computed(() => ICON_MAP[this.name()]);
}
