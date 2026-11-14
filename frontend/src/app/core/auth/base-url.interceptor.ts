import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { AppConfigService } from '@/core/config/app-config.service';

/** Prefixes every root-relative request ("/users") with the backend URL from `config.json`. */
export const baseUrlInterceptor: HttpInterceptorFn = (request, next) => {
  const apiBaseUrl = inject(AppConfigService).apiUrl;
  const isRelativeApiCall = request.url.startsWith('/');
  return next(isRelativeApiCall ? request.clone({ url: `${apiBaseUrl}${request.url}` }) : request);
};
