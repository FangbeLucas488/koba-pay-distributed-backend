import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { Register } from '@/features/auth/register/register';
import { AppConfigService } from '@/core/config/app-config.service';

describe('Register', () => {
  let fixture: ComponentFixture<Register>;
  let http: HttpTestingController;

  const element = () => fixture.nativeElement as HTMLElement;
  const fill = (selector: string, value: string) => {
    const input = element().querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
  };
  const submit = async () => {
    element().querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    fixture.detectChanges();
  };

  beforeEach(async () => {
    sessionStorage.clear();
    localStorage.clear();
    await TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AppConfigService, useValue: 'http://api.test' },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
  });

  afterEach(() => {
    sessionStorage.clear();
    TestBed.resetTestingModule();
  });

  it('does not call the API and shows errors when the form is empty', async () => {
    await submit();
    http.expectNone(() => true);
    const errors = Array.from(element().querySelectorAll('[role="alert"]')).map((node) =>
      node.textContent?.trim(),
    );
    expect(errors).toContain('Saisissez votre nom.');
    expect(errors).toContain("Vous devez accepter les conditions d'utilisation.");
  });

  it('rejects mismatching passwords and passwords without a digit', async () => {
    fill('#register-password', 'motdepasse');
    fill('#register-confirm-password', 'autrechose');
    await submit();
    const text = element().textContent;
    expect(text).toContain('au moins un chiffre');
    expect(text).toContain('Les mots de passe ne correspondent pas.');
  });

  it('sends a normalized payload when the form is valid', async () => {
    fill('#register-last-name', ' Koné ');
    fill('#register-first-name', 'Awa');
    fill('#register-phone', '07 12 34 56 78');
    fill('#register-email', 'Awa.Kone@Exemple.com');
    fill('#register-password', 'secret123');
    fill('#register-confirm-password', 'secret123');
    const terms = element().querySelector<HTMLInputElement>('input[type="checkbox"]')!;
    terms.click();
    fixture.detectChanges();
    await submit();

    const request = http.expectOne((req) => req.url.endsWith('/auth/register'));
    expect(request.request.body).toEqual({
      lastName: 'Koné',
      firstName: 'Awa',
      phoneNumber: '+2250712345678', // was: phone
      email: 'awa.kone@exemple.com',
      password: 'secret123',
    });
    request.flush(
      { message: 'Ce numéro est déjà utilisé.' },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(element().textContent).toContain('Ce numéro est déjà utilisé.');
  });
});
