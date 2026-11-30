import { describe, expect, it } from 'vitest';
import { keyAction } from '../src/game/keys';

describe('raccourcis clavier de l’atelier', () => {
  it('flèches → déplacement d’une case', () => {
    expect(keyAction({ key: 'ArrowLeft' }, false)).toEqual({ type: 'nudge', dx: -1, dy: 0 });
    expect(keyAction({ key: 'ArrowRight' }, false)).toEqual({ type: 'nudge', dx: 1, dy: 0 });
    expect(keyAction({ key: 'ArrowUp' }, false)).toEqual({ type: 'nudge', dx: 0, dy: -1 });
    expect(keyAction({ key: 'ArrowDown' }, true)).toEqual({ type: 'nudge', dx: 0, dy: 1 });
  });
  it('Espace et Entrée lancent, sauf sur un bouton, en répétition ou pendant la victoire', () => {
    expect(keyAction({ key: ' ' }, false)).toEqual({ type: 'toggleRun' });
    expect(keyAction({ key: 'Enter' }, false)).toEqual({ type: 'toggleRun' });
    expect(keyAction({ key: ' ' }, true)).toBeNull();
    expect(keyAction({ key: 'Enter', repeat: true }, false)).toBeNull();
  });
  it('rotation, retrait, sortie, majuscules comprises', () => {
    expect(keyAction({ key: 'r' }, false)).toEqual({ type: 'rotate', dir: 1 });
    expect(keyAction({ key: 'R' }, false)).toEqual({ type: 'rotate', dir: 1 });
    expect(keyAction({ key: 'e' }, false)).toEqual({ type: 'rotate', dir: 1 });
    expect(keyAction({ key: 'Q' }, false)).toEqual({ type: 'rotate', dir: -1 });
    expect(keyAction({ key: 'Delete' }, false)).toEqual({ type: 'remove' });
    expect(keyAction({ key: 'Backspace' }, false)).toEqual({ type: 'remove' });
    expect(keyAction({ key: 'Escape' }, true)).toEqual({ type: 'exit' });
  });
  it('N passe à la pièce suivante, Maj+N à la précédente', () => {
    expect(keyAction({ key: 'n' }, false)).toEqual({ type: 'cycle', dir: 1 });
    expect(keyAction({ key: 'N', shiftKey: true }, false)).toEqual({ type: 'cycle', dir: -1 });
  });
  it('raccourcis du navigateur et touches inconnues ignorés', () => {
    expect(keyAction({ key: 'r', ctrlKey: true }, false)).toBeNull();
    expect(keyAction({ key: 'q', metaKey: true }, false)).toBeNull();
    expect(keyAction({ key: 'ArrowLeft', altKey: true }, false)).toBeNull();
    expect(keyAction({ key: 'x' }, false)).toBeNull();
    expect(keyAction({ key: 'Tab' }, false)).toBeNull();
  });
});
