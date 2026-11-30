// Polices embarquées (l'appli Android marche hors ligne).
import '@fontsource/fraunces/600.css';
import '@fontsource/fraunces/800.css';
import '@fontsource/fraunces/700-italic.css';
import '@fontsource/nunito/600.css';
import '@fontsource/nunito/800.css';
import './styles.css';
import { App } from './game/app';
import { installTestHooks } from './game/test-hooks';
import { initNatif } from './native/natif';

const canvas = document.getElementById('board') as HTMLCanvasElement;
const ui = document.getElementById('ui') as HTMLElement;
const app = new App(canvas, ui);
installTestHooks(app);
app.start();
initNatif(app);
