import { ComponentFixture, TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { WinnerStanding } from '../../../domain/game/state/winner.store';
import { WinnerSceneComponent } from './winner-scene.component';

function standing(place: number, teamId: string, score: number, image: string): WinnerStanding {
  return { place, teamId, name: teamId, score, image, scheduleId: null };
}

const podium = [
  standing(1, 'one', 90, '/team-icons/icon_tben_f6b900.png'),
  standing(2, 'two', 60, '/team-icons/icon_tben_0149f9.png'),
  standing(3, 'three', 40, '/team-icons/icon_s_b217fe.png'),
];
const others = [
  standing(4, 'four', 12, '/team-icons/icon_s_eeea05.png'),
  standing(5, 'five', 10, '/team-icons/icon_s_eeea05.png'),
];

function winnerRow(host: HTMLElement, surface: 'admin' | 'tv', id: string): HTMLElement | null {
  return host.querySelector<HTMLElement>(`[data-testid="${surface}-winner-team-row-${id}"]`);
}

function revealDelays(host: HTMLElement): string[] {
  return [...host.querySelectorAll<HTMLElement>('.winner-scene__pedestal')].map((pedestal) =>
    pedestal.style.getPropertyValue('--reveal-delay'),
  );
}

describe('WinnerSceneComponent', () => {
  let fixture: ComponentFixture<WinnerSceneComponent>;
  let host: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [WinnerSceneComponent] }).compileComponents();
    fixture = TestBed.createComponent(WinnerSceneComponent);
    fixture.componentRef.setInput('podium', podium);
    fixture.componentRef.setInput('others', others);
    fixture.componentRef.setInput('roomCode', 'AKKU');
    fixture.componentRef.setInput('surface', 'tv');
    fixture.detectChanges();
    host = fixture.nativeElement as HTMLElement;
  });

  afterEach(() => {
    fixture.destroy();
    TestBed.resetTestingModule();
  });

  it('shows the podium, remaining standings and room code', () => {
    expect(host.querySelectorAll('.winner-scene__pedestal')).toHaveLength(3);
    expect(winnerRow(host, 'tv', 'one')?.getAttribute('aria-label')).toBe(
      'First place: one, 90 points',
    );
    expect(winnerRow(host, 'tv', 'four')?.textContent).toContain('4.');
    expect(host.querySelector('header')?.textContent).toContain('AKKU');
  });

  it('exposes row and podium score selectors for both surfaces', () => {
    expect(winnerRow(host, 'tv', 'four')?.style.getPropertyValue('--team-color')).toBe('#EEEA05');
    expect(winnerRow(host, 'tv', 'one')?.style.getPropertyValue('--team-color')).toBe('#F6B900');
    expect(host.querySelector('[data-testid="winner-podium"]')).not.toBeNull();
    expect(
      host.querySelector('[data-testid="tv-winner-podium-place-1"]')?.textContent?.trim(),
    ).toBe('1');
    expect(
      host.querySelector('[data-testid="tv-winner-podium-score-1"]')?.textContent?.trim(),
    ).toBe('90');
    expect(
      host.querySelector('[data-testid="tv-winner-podium-score-2"]')?.textContent?.trim(),
    ).toBe('60');
    expect(
      host.querySelector('[data-testid="tv-winner-podium-score-3"]')?.textContent?.trim(),
    ).toBe('40');

    fixture.componentRef.setInput('surface', 'admin');
    fixture.detectChanges();
    expect(winnerRow(host, 'admin', 'four')).not.toBeNull();
    expect(host.querySelector('[data-testid="admin-winner-podium-score-1"]')).not.toBeNull();
    expect(winnerRow(host, 'tv', 'four')).toBeNull();
  });

  it('reveals the podium from third to first place', () => {
    expect(revealDelays(host)).toEqual(['4.7s', '2.45s', '0.15s']);
    expect(host.querySelector('.winner-scene__crown')).not.toBeNull();
  });

  it('reveals one or two teams without waiting for missing places', () => {
    fixture.componentRef.setInput('podium', podium.slice(0, 2));
    fixture.detectChanges();
    expect(revealDelays(host)).toEqual(['2.45s', '0.15s']);

    fixture.componentRef.setInput('podium', podium.slice(0, 1));
    fixture.detectChanges();
    expect(revealDelays(host)).toEqual(['0.15s']);
  });

  it('loops only longer standings and hides the duplicated rows from tests and assistive technology', () => {
    fixture.componentRef.setInput('others', [
      ...others,
      standing(6, 'six', 7, ''),
      standing(7, 'seven', 5, ''),
    ]);
    fixture.detectChanges();

    const list = host.querySelector<HTMLElement>('[data-testid="winner-remaining-standings"]');
    expect(list?.classList.contains('winner-scene__standings--auto')).toBe(true);
    expect(list?.style.getPropertyValue('--scroll-duration')).toBe('15.2s');
    expect(list?.querySelectorAll('.winner-scene__standings-set')).toHaveLength(2);
    expect(list?.querySelectorAll('[data-testid^="tv-winner-team-row-"]')).toHaveLength(4);
    expect(list?.querySelectorAll('.winner-scene__standings-set[aria-hidden="true"]')).toHaveLength(
      1,
    );

    fixture.componentRef.setInput('others', others);
    fixture.detectChanges();
    expect(list?.querySelectorAll('.winner-scene__standings-set')).toHaveLength(1);
  });

  it('shows a waiting state without teams', () => {
    fixture.componentRef.setInput('podium', []);
    fixture.componentRef.setInput('others', []);
    fixture.detectChanges();
    expect(host.querySelectorAll('.winner-scene__pedestal')).toHaveLength(0);
    expect(host.querySelector('[role="status"]')?.textContent).toContain(
      'Waiting for final scores',
    );
  });
});
