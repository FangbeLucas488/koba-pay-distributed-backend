import { inject, Injectable } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';

const APPLICATION_NAME = 'KobaPay';

/** Builds browser titles like "KobaPay — Connexion" from the `title` of each route. */
@Injectable({ providedIn: 'root' })
export class AppTitleStrategy extends TitleStrategy {
  private readonly browserTitle = inject(Title);

  override updateTitle(routerState: RouterStateSnapshot): void {
    const routeTitle = this.buildTitle(routerState);
    this.browserTitle.setTitle(routeTitle ? `${APPLICATION_NAME} — ${routeTitle}` : APPLICATION_NAME);
  }
}
