import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';

import { ToastService } from './toast.service';

describe('ToastService', () => {
  let service: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ToastService);
  });

  it('adds a success toast with its message and default duration', () => {
    service.success('Saved', 'Your changes were saved.');

    expect(service.toasts()).toEqual([
      {
        id: 1,
        kind: 'success',
        title: 'Saved',
        message: 'Your changes were saved.',
        durationMs: 4_500,
      },
    ]);
  });

  it('uses the default duration for each toast kind', () => {
    service.success('Saved');
    service.info('Notice');
    service.error('Failed');

    expect(
      service.toasts().map(({ kind, message, durationMs }) => [kind, message, durationMs]),
    ).toEqual([
      ['success', null, 4_500],
      ['info', null, 4_500],
      ['error', null, 7_000],
    ]);
  });

  it('uses a custom duration when provided', () => {
    service.error('Failed', 'Try again.', { durationMs: 12_000 });

    expect(service.toasts()[0]).toMatchObject({ durationMs: 12_000 });
  });

  it('assigns increasing IDs and dismisses only the requested toast', () => {
    service.success('First');
    service.info('Second');
    service.success('Third');
    service.dismiss(2);

    expect(service.toasts().map(({ id }) => id)).toEqual([1, 3]);
  });

  it('keeps only the four most recent toasts', () => {
    service.info('First');
    service.info('Second');
    service.info('Third');
    service.info('Fourth');
    service.info('Fifth');

    expect(service.toasts().map(({ id, title }) => [id, title])).toEqual([
      [2, 'Second'],
      [3, 'Third'],
      [4, 'Fourth'],
      [5, 'Fifth'],
    ]);
  });

  it('clears all toasts', () => {
    service.success('Saved');
    service.error('Failed');

    service.clear();

    expect(service.toasts()).toEqual([]);
  });
});
