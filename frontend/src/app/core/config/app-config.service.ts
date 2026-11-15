import { Injectable } from '@angular/core';

/** Shape of `config.json`. Add new runtime settings here. */
export interface AppConfig {
  /** Backend base URL, e.g. "https://api.example.com/api/v1". */
  apiUrl: string;
}

const CONFIG_FILE_URL = 'config.json';

/** Loads `config.json` once at startup so the same build runs on any environment. */
@Injectable({ providedIn: 'root' })
export class AppConfigService {
  private config: AppConfig | null = null;

  /** Called by the app initializer, before the first route is activated. */
  async load(): Promise<void> {
    // `fetch` on purpose: HTTP interceptors (base URL, auth) must not touch this request.
    const response = await fetch(CONFIG_FILE_URL, { cache: 'no-store' });
    if (!response.ok) {
      throw new Error(`Unable to load ${CONFIG_FILE_URL} (HTTP ${response.status}).`);
    }

    let loaded: Partial<AppConfig>;
    try {
      loaded = (await response.json()) as Partial<AppConfig>;
    } catch {
      throw new Error(`${CONFIG_FILE_URL} is not valid JSON.`);
    }
    if (typeof loaded.apiUrl !== 'string' || loaded.apiUrl.trim() === '') {
      throw new Error(`"apiUrl" is missing or empty in ${CONFIG_FILE_URL}.`);
    }
    // Strip trailing slashes: endpoints already start with "/".
    this.config = { apiUrl: loaded.apiUrl.trim().replace(/\/+$/, '') };
  }

  get apiUrl(): string {
    if (!this.config) throw new Error('AppConfigService used before load() completed.');
    return this.config.apiUrl;
  }

  /** Gateway root (`apiUrl` without its `/api/v1` suffix): the identity endpoints live there. */
  get gatewayUrl(): string {
    const apiVersionSuffix = '/api/v1';
    if (!this.apiUrl.endsWith(apiVersionSuffix)) {
      throw new Error(`"apiUrl" must end with "${apiVersionSuffix}".`);
    }
    return this.apiUrl.slice(0, -apiVersionSuffix.length);
  }
}
