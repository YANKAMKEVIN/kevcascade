import './styles.css';
import { App } from './game/app';
import { installTestHooks } from './game/test-hooks';

const canvas = document.getElementById('board') as HTMLCanvasElement;
const ui = document.getElementById('ui') as HTMLElement;
const app = new App(canvas, ui);
installTestHooks(app);
app.start();
