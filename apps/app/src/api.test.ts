import { describe, expect, it } from 'vitest';
import { montarCabecalhos } from './api';

describe('cabecalhos API app', () => {
  it('envia token CSRF e JSON somente quando ha corpo', () => {
    expect(montarCabecalhos({ headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'abc' }, true))
      .toEqual({ Accept: 'application/json', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': 'abc' });
    expect(montarCabecalhos(null)).toEqual({ Accept: 'application/json' });
  });
});
