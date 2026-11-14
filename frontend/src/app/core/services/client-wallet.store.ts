import { httpResource } from '@angular/common/http';
import { computed, inject, Injectable } from '@angular/core';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { Wallet } from '@/core/models/wallet.model';
import { readResourceValue } from '@/core/utils/resource.util';

/** Wallet of the signed-in client, shared by the wallet page and the deposit/withdrawal page. */
@Injectable({ providedIn: 'root' })
export class ClientWalletStore {
  private readonly authService = inject(AuthService);

  readonly walletResource = httpResource<Wallet>(() => {
    const user = this.authService.currentUser();
    return user ? { url: API_ENDPOINTS.wallets.byOwner(user.id) } : undefined;
  });

  readonly wallet = computed(() => readResourceValue(this.walletResource));

  reload(): void {
    this.walletResource.reload();
  }
}
