/** Gestes tactiles réels (événements touch → pointer de type « touch ») via le protocole Chromium. */
import type { CDPSession, Page } from '@playwright/test';

export class Finger {
  private constructor(private readonly cdp: CDPSession) {}

  static async on(page: Page): Promise<Finger> {
    return new Finger(await page.context().newCDPSession(page));
  }

  private send(type: 'touchStart' | 'touchMove' | 'touchEnd', x: number, y: number): Promise<unknown> {
    const touchPoints = type === 'touchEnd' ? [] : [{ x, y, id: 1, radiusX: 6, radiusY: 6, force: 1 }];
    return this.cdp.send('Input.dispatchTouchEvent', { type, touchPoints });
  }

  /** Pose le doigt en (x0, y0), glisse jusqu'en (x1, y1), relève. */
  async drag(x0: number, y0: number, x1: number, y1: number, steps = 10): Promise<void> {
    await this.send('touchStart', x0, y0);
    for (let i = 1; i <= steps; i++) await this.send('touchMove', x0 + ((x1 - x0) * i) / steps, y0 + ((y1 - y0) * i) / steps);
    await this.send('touchEnd', x1, y1);
  }

  async tap(x: number, y: number): Promise<void> {
    await this.send('touchStart', x, y);
    await this.send('touchEnd', x, y);
  }
}
