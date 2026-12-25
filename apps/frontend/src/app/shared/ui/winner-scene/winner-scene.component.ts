import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { ClientSurface } from '../../../domain/game/models/client-surface.model';
import { teamIconColor } from '../../../domain/game/models/team-icon.utils';
import { WinnerStanding } from '../../../domain/game/state/winner.store';
import { BrandLetteringComponent } from '../brand-lettering/brand-lettering.component';

const PLACE_NAMES = ['First', 'Second', 'Third'] as const;
const PODIUM_REVEAL_DELAYS = ['0.15s', '2.45s', '4.7s'] as const;
const VISIBLE_STANDINGS = 3;
const SCROLL_SECONDS_PER_TEAM = 3.8;

@Component({
  selector: 'rr-winner-scene',
  standalone: true,
  imports: [BrandLetteringComponent],
  templateUrl: './winner-scene.component.html',
  styleUrl: './winner-scene.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WinnerSceneComponent {
  readonly podium = input.required<readonly WinnerStanding[]>();
  readonly others = input.required<readonly WinnerStanding[]>();
  readonly roomCode = input('');
  readonly surface = input<ClientSurface>('tv');

  readonly autoScroll = computed(() => this.others().length > VISIBLE_STANDINGS);
  readonly scrollDuration = computed(() => `${this.others().length * SCROLL_SECONDS_PER_TEAM}s`);

  teamColor(image: string): string {
    return teamIconColor(image) ?? 'var(--primary)';
  }

  /** The last occupied place is revealed first, so small games do not wait for missing teams. */
  revealDelay(place: number): string {
    return PODIUM_REVEAL_DELAYS[this.podium().length - place];
  }

  podiumLabel(standing: WinnerStanding): string {
    return `${PLACE_NAMES[standing.place - 1]} place: ${standing.name}, ${standing.score} points`;
  }
}
