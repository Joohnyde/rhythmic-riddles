import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, Subscription } from 'rxjs';
import { DefaultMessage } from '../messages/default.messages';
import { GameServerMessage } from '../messages/game-server-message.types';
import { S3WelcomeMessage } from '../messages/stage3.messages';
import { ClientSurface } from '../models/client-surface.model';
import { routeForStage } from '../models/game-stage.model';
import { TeamScore } from '../models/team-score.model';

const PODIUM_SIZE = 3;

interface WinnerState {
  readonly scores: readonly TeamScore[];
}

export interface WinnerStanding extends TeamScore {
  readonly place: number;
}

interface WinnerVm {
  readonly podium: readonly WinnerStanding[];
  readonly others: readonly WinnerStanding[];
}

/** Equal scores keep the order sent by the server. */
function rankTeams(scores: readonly TeamScore[]): readonly WinnerStanding[] {
  return [...scores]
    .sort((left, right) => right.score - left.score)
    .map((team, index) => ({ ...team, place: index + 1 }));
}

function createInitialWinnerState(): WinnerState {
  return {
    scores: [],
  };
}

@Injectable({ providedIn: 'root' })
export class WinnerStore {
  private readonly router = inject(Router);
  private readonly state = signal<WinnerState>(createInitialWinnerState());
  private sub?: Subscription;

  readonly vm = computed<WinnerVm>(() => {
    const standings = rankTeams(this.state().scores);
    return {
      podium: standings.slice(0, PODIUM_SIZE),
      others: standings.slice(PODIUM_SIZE),
    };
  });

  connect(messages$: Observable<GameServerMessage>, surface: ClientSurface): void {
    this.disconnect();
    this.sub = messages$.subscribe((message) => this.handleMessage(message, surface));
  }

  disconnect(): void {
    this.sub?.unsubscribe();
    this.sub = undefined;
    this.state.set(createInitialWinnerState());
  }

  private handleMessage(message: DefaultMessage, surface: ClientSurface): void {
    if (message.type !== 'welcome') {
      return;
    }

    const welcome = message as S3WelcomeMessage;
    if (welcome.stage === 'winner') {
      this.state.set({ scores: welcome.scores });
      return;
    }

    this.disconnect();
    void this.router.navigate(routeForStage(surface, welcome.stage));
  }
}
