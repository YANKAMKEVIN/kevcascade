/** Échantillons des fonctions mathématiques de JavaScript que le portage Kotlin doit reproduire au bit près. */
import { bits, mulberry32 } from './commun';

export function mathsFixture() {
  const rng = mulberry32(4242);
  const valeurs: number[] = [0, -0, 1, -1, Math.PI, -Math.PI, Math.PI / 2, Math.PI / 4, 1e-300, 1e-9, 0.5, 2, 1e5, 3e5];
  for (let i = 0; i < 600; i++) valeurs.push((rng() - 0.5) * 20);
  for (let i = 0; i < 200; i++) valeurs.push((rng() - 0.5) * 2000);
  for (let i = 0; i < 100; i++) valeurs.push((rng() - 0.5) * 1e-4);
  const angles = [];
  for (let deg = -720; deg <= 720; deg += 15) angles.push(deg * (Math.PI / 180));
  const un = [...valeurs, ...angles].map((v) => [bits(v), bits(Math.sin(v)), bits(Math.cos(v)), bits(Math.atan(v)), bits(Math.round(v))]);
  const deux = [];
  for (let i = 0; i < 800; i++) {
    const a = i < 40 ? [0, -0, 1, -1, 0.5][i % 5]! : (rng() - 0.5) * (i % 3 === 0 ? 1e-3 : 30);
    const b = i < 40 ? [0, -0, 1, -1, -0.5, 3, -3, 1e-300][Math.floor(i / 5)]! : (rng() - 0.5) * (i % 4 === 0 ? 1e3 : 30);
    deux.push([bits(a), bits(b), bits(Math.atan2(a, b)), bits(Math.hypot(a, b))]);
  }
  return { un, deux };
}
