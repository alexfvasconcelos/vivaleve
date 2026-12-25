import { describe, expect, it } from 'vitest';
import { montarCabecalhos } from './api';

describe('cabecalhos API painel', () => {
  it('envia token CSRF e JSON somente quando ha corpo', () => {
    expect(montarCabecalhos({ headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'xyz' }, true))
      .toEqual({ Accept: 'application/json', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': 'xyz' });
    expect(montarCabecalhos(null)).toEqual({ Accept: 'application/json' });
  });
});
