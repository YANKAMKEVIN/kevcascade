/** Palette de la direction artistique (identique aux prompts des illustrations). */
export const PAL = {
  night: '#14213d',
  ink: '#2b1d3a',
  honey: '#c8874a',
  honeyLight: '#e6b070',
  brass: '#d9a441',
  paper: '#f4e6c8',
  lumi: '#ffcf5a',
  lumiCore: '#fff6d8',
  teal: '#4fd1c5',
  coral: '#ff6b5b',
  wallTop: '#6b4a3a',
  wallBottom: '#3a2636',
} as const;

export const WORLD_TINT: Record<string, { sky: string; glow: string }> = {
  etabli: { sky: '#2a1d2e', glow: 'rgba(255, 190, 110, 0.18)' },
  jardin: { sky: '#10262c', glow: 'rgba(110, 230, 200, 0.14)' },
  toits: { sky: '#141a38', glow: 'rgba(170, 180, 255, 0.14)' },
};
