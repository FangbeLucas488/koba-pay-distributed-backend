import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import {
  ApplicationConfig,
  inject,
  LOCALE_ID,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import {
  provideRouter,
  TitleStrategy,
  withComponentInputBinding,
  withInMemoryScrolling,
} from '@angular/router';
import { routes } from './app.routes';
import { baseUrlInterceptor } from '@/core/auth/base-url.interceptor';
import { AppTitleStrategy } from '@/core/routing/app-title-strategy';
import { authInterceptor } from '@/core/auth/auth.interceptor';
import { AppConfigService } from './core/config/app-config.service';

// French locale drives date formatting (e.g. "12 oct. 2026").
registerLocaleData(localeFr);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideAppInitializer(() => inject(AppConfigService).load()),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withInMemoryScrolling({ anchorScrolling: 'enabled', scrollPositionRestoration: 'top' }),
    ),
    // Order matters: the base URL is resolved first, then the auth header is attached.
    provideHttpClient(withInterceptors([baseUrlInterceptor, authInterceptor])),
    { provide: LOCALE_ID, useValue: 'fr' },
    { provide: TitleStrategy, useClass: AppTitleStrategy },
  ],
};
