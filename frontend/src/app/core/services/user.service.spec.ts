import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { CreateUserPayload, UpdateUserPayload, User } from '@/core/models/user.model';
import { UserService } from './user.service';

const USER: User = {
  id: 5,
  lastName: 'Kone',
  firstName: 'Awa',
  email: 'awa@example.com',
  phoneNumber: '+2250102030405',
  role: 'USER',
  createdAt: '2026-10-28T10:00:00Z',
  walletId: 7,
};

const USER_CREATE_PAYLOAD: CreateUserPayload = {
  lastName: 'Kone',
  firstName: 'Awa',
  email: 'awa@example.com',
  phoneNumber: '+2250102030405',
  role: 'USER',
  password: 'Secret123',
};

const USER_UPDATE_PAYLOAD: UpdateUserPayload = {
  lastName: 'Kone',
  firstName: 'Awa',
  email: 'awa@example.com',
  phoneNumber: '+2250102030405',
  role: 'USER',
};

describe('UserService', () => {
  let service: UserService;
  let httpController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(UserService);
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpController.verify());

  it('gets the user with the given ID', () => {
    let result: User | undefined;

    service.getById(5).subscribe((user) => (result = user));

    const request = httpController.expectOne(API_ENDPOINTS.users.byId(5));
    expect(request.request.method).toBe('GET');
    request.flush(USER);
    expect(result).toEqual(USER);
  });

  it('creates a user with the provided payload', () => {
    let result: User | undefined;

    service.create(USER_CREATE_PAYLOAD).subscribe((user) => (result = user));

    const request = httpController.expectOne(API_ENDPOINTS.users.collection);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(USER_CREATE_PAYLOAD);
    request.flush(USER);
    expect(result).toEqual(USER);
  });

  it('updates the user with the given ID and payload', () => {
    let result: User | undefined;

    service.update(5, USER_UPDATE_PAYLOAD).subscribe((user) => (result = user));

    const request = httpController.expectOne(API_ENDPOINTS.users.byId(5));
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(USER_UPDATE_PAYLOAD);
    request.flush(USER);
    expect(result).toEqual(USER);
  });

  it('deletes the user with the given ID', () => {
    service.delete(5).subscribe();

    const request = httpController.expectOne(API_ENDPOINTS.users.byId(5));
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
  });
});
