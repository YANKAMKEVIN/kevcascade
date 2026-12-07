/** Écran titre, carte des mondes et réglages. */
import { LEVELS, levelById, WORLDS } from '../core/levels';
import { continueLevelId, isUnlocked, totalStars } from '../core/progress';
import type { SaveData, Settings } from '../core/save/save';
import { h, iconButton } from './dom';
import { cascade } from './habillage/cascade';
import { graver, levier } from './habillage/levier';
import { compteur, ENTREES_TITRE, noteDeReprise, type EntreeId } from './habillage/vocabulaire';

export function titleScreen(save: SaveData, a: { play(): void; map(): void; settings(): void }): HTMLElement {
  const started = Object.keys(save.levels).length > 0;
  const next = levelById(continueLevelId(save));
  const t = totalStars(save);
  const actions: Record<EntreeId, () => void> = { lancer: a.play, dioramas: a.map, reglages: a.settings };
  const leviers = ENTREES_TITRE.map((e, rang) =>
    levier(e.libelle, {
      teinte: e.id === 'lancer' ? 'laque' : 'bois',
      testid: e.testid,
      rang,
      note: e.id === 'lancer' && next ? noteDeReprise(next.id, next.name, started) : undefined,
      onclick: actions[e.id],
    }),
  );
  const coffret = h(
    'section',
    { class: 'coffret', 'aria-labelledby': 'titre-jeu' },
    cascade(),
    h(
      'div',
      { class: 'coffret__enseigne' },
      h('h1', { class: 'logo', id: 'titre-jeu' }, 'Mécanimo'),
      h('p', { class: 'tagline' }, 'Place, lance… et regarde la réaction en chaîne rallumer les lanternes.'),
    ),
    h('nav', { class: 'title-actions', 'aria-label': 'Menu principal' }, ...leviers),
    h('p', { class: 'credit compteur' }, h('span', { class: 'compteur__rouleaux' }, compteur(t.got, t.max))),
  );
  const el = h('div', { class: 'screen title-screen', 'data-testid': 'title' }, coffret);
  el.style.backgroundImage = 'url(assets/fond_titre.webp)';
  return el;
}

/** Cadenas de laiton des dioramas encore fermés (décoratif : le nom du bouton dit « verrouillé »). */
const CADENAS =
  '<svg viewBox="0 0 24 24"><path d="M7.5 10V7.5a4.5 4.5 0 0 1 9 0V10" fill="none" stroke="#6b5320" stroke-width="2.4"/><rect x="5" y="10" width="14" height="11" rx="1.5" fill="#b8902f" stroke="#6b5320" stroke-width="1.2"/><circle cx="12" cy="15" r="1.6" fill="#3a2a10"/></svg>';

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
        unlocked ? h('span', { class: 'level-num' }, l.id.split('-')[1] ?? l.id) : h('span', { class: 'cadenas', 'aria-hidden': 'true', html: CADENAS }),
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
  const resetBtn = levier('Effacer la progression', { compact: true });
  resetBtn.addEventListener('click', () => {
    if (!armed) {
      armed = true;
      graver(resetBtn, 'Toucher encore pour confirmer');
      resetBtn.classList.add('levier--arme');
      return;
    }
    a.reset();
  });
  const back = h(
    'div',
    { class: 'modal-back' },
    h(
      'div',
      { class: 'modal panneau-laque', role: 'dialog', 'aria-label': 'Réglages' },
      h('h2', {}, 'Réglages'),
      h('div', { class: 'settings-list' }, toggle('sfx', 'Effets sonores'), toggle('music', 'Musique'), toggle('haptics', 'Vibrations')),
      h('div', { class: 'row' }, resetBtn),
      h('div', { class: 'row' }, levier('Fermer', { teinte: 'laque', compact: true, onclick: a.close })),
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
