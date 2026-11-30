/** Écran titre, carte des mondes et réglages. */
import { LEVELS, WORLDS } from '../core/levels';
import { continueLevelId, isUnlocked, totalStars } from '../core/progress';
import type { SaveData, Settings } from '../core/save/save';
import { h, iconButton } from './dom';

export function titleScreen(save: SaveData, a: { play(): void; map(): void; settings(): void }): HTMLElement {
  const started = Object.keys(save.levels).length > 0;
  const el = h(
    'div',
    { class: 'screen title-screen', 'data-testid': 'title' },
    h('div', {}, h('h1', { class: 'logo' }, 'Mécanimo'), h('p', { class: 'tagline' }, 'Place, lance… et regarde la réaction en chaîne rallumer les lanternes.')),
    h(
      'div',
      { class: 'title-actions' },
      h('button', { class: 'btn go', onclick: a.play, 'data-testid': 'play' }, started ? 'Continuer' : 'Jouer'),
      h('button', { class: 'btn secondary', onclick: a.map, 'data-testid': 'open-map' }, 'Niveaux'),
      h('button', { class: 'btn secondary', onclick: a.settings }, 'Réglages'),
      h('p', { class: 'credit' }, `Mécanimo · ${totalStars(save).got} / ${totalStars(save).max} étoiles`),
    ),
  );
  el.style.backgroundImage = 'url(assets/fond_titre.webp)';
  return el;
}

export function mapScreen(save: SaveData, a: { back(): void; open(id: string): void }): HTMLElement {
  const cur = continueLevelId(save);
  const t = totalStars(save);
  const root = h(
    'div',
    { class: 'screen map-screen', 'data-testid': 'map' },
    h('div', { class: 'map-head' }, iconButton('back', 'Retour', a.back), h('h2', {}, 'Les dioramas'), h('span', { class: 'star-total' }, `★ ${t.got} / ${t.max}`)),
  );
  for (const w of WORLDS) {
    const grid = h('div', { class: 'levels' });
    for (const l of LEVELS.filter((x) => x.world === w.id)) {
      const rec = save.levels[l.id];
      const unlocked = isUnlocked(save, l.id);
      const stars = h('span', { class: 'stars' }, ...[0, 1, 2].map((i) => h('span', { class: i < (rec?.stars ?? 0) ? 'on' : '' }, '★')));
      const btn = h(
        'button',
        {
          class: `level-btn${unlocked ? '' : ' locked'}${l.id === cur ? ' current' : ''}`,
          'aria-label': `Niveau ${l.id} ${l.name}${unlocked ? '' : ' (verrouillé)'}`,
          'data-testid': `level-${l.id}`,
          onclick: () => unlocked && a.open(l.id),
        },
        unlocked ? l.id.split('-')[1] ?? l.id : '🔒',
        stars,
      );
      grid.append(btn);
    }
    const banner = h('div', { class: 'world-banner' }, h('div', {}, h('h3', {}, w.name), h('p', {}, w.subtitle)));
    banner.style.backgroundImage = `url(assets/fond_${w.id}.webp)`;
    root.append(h('section', { class: 'world' }, banner, grid));
  }
  return root;
}

export function settingsModal(s: Settings, a: { change(next: Settings): void; reset(): void; close(): void }): HTMLElement {
  const cur = { ...s };
  const toggle = (key: keyof Settings, label: string): HTMLElement => {
    const input = h('input', { type: 'checkbox', 'aria-label': label });
    input.checked = cur[key];
    input.addEventListener('change', () => {
      cur[key] = input.checked;
      a.change({ ...cur });
    });
    return h('label', { class: 'toggle' }, label, input);
  };
  let armed = false;
  const resetBtn = h('button', { class: 'btn secondary' }, 'Effacer la progression');
  resetBtn.addEventListener('click', () => {
    if (!armed) {
      armed = true;
      resetBtn.textContent = 'Toucher encore pour confirmer';
      return;
    }
    a.reset();
  });
  const back = h(
    'div',
    { class: 'modal-back' },
    h(
      'div',
      { class: 'modal', role: 'dialog', 'aria-label': 'Réglages' },
      h('h2', {}, 'Réglages'),
      h('div', { class: 'settings-list' }, toggle('sfx', 'Effets sonores'), toggle('music', 'Musique'), toggle('haptics', 'Vibrations')),
      h('div', { class: 'row' }, resetBtn),
      h('div', { class: 'row' }, h('button', { class: 'btn', onclick: a.close }, 'Fermer')),
    ),
  );
  back.addEventListener('click', (e) => {
    if (e.target === back) a.close();
  });
  // Échap ferme la fenêtre ; le focus y entre dès l'ouverture (premier réglage).
  back.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      e.stopPropagation();
      a.close();
    }
  });
  queueMicrotask(() => (back.querySelector('input') as HTMLInputElement | null)?.focus());
  return back;
}
