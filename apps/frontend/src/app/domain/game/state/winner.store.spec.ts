import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GameServerMessage } from '../messages/game-server-message.types';
import { TeamScore } from '../models/team-score.model';
import { WinnerStore } from './winner.store';

function score(teamId: string, points: number): TeamScore {
  return { teamId, name: teamId, image: '', score: points, scheduleId: null };
}

function welcome(scores: TeamScore[]): GameServerMessage {
  return { type: 'welcome', stage: 'winner', scores } as GameServerMessage;
}

function podiumIds(store: WinnerStore): string[] {
  return store.vm().podium.map((standing) => standing.teamId);
}

describe('WinnerStore', () => {
  let store: WinnerStore;
  let messages$: Subject<GameServerMessage>;
  const navigate = vi.fn();

  beforeEach(() => {
    navigate.mockReset().mockResolvedValue(true);
    TestBed.configureTestingModule({
      providers: [WinnerStore, { provide: Router, useValue: { navigate } }],
    });
    store = TestBed.inject(WinnerStore);
    messages$ = new Subject<GameServerMessage>();
  });

  afterEach(() => {
    store.disconnect();
    TestBed.resetTestingModule();
  });

  it('hydrates and replaces final scores from winner snapshots', () => {
    store.connect(messages$, 'tv');

    messages$.next(welcome([score('one', 30)]));
    messages$.next(welcome([score('one', 30), score('two', 10)]));

    expect(podiumIds(store)).toEqual(['one', 'two']);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('leaves the winner page of its own surface when the stage changes', () => {
    const lobby = { type: 'welcome', stage: 'lobby', teams: [] } as GameServerMessage;

    store.connect(messages$, 'admin');
    messages$.next(lobby);
    expect(navigate).toHaveBeenLastCalledWith(['admin', 'lobby']);
    expect(messages$.observed).toBe(false);

    store.connect(messages$, 'tv');
    messages$.next(lobby);
    expect(navigate).toHaveBeenLastCalledWith(['lobby']);
  });

  it('ignores snapshots after it was disconnected', () => {
    store.connect(messages$, 'tv');
    messages$.next(welcome([score('one', 30)]));

    store.disconnect();
    messages$.next(welcome([score('stale', 99)]));

    expect(store.vm()).toEqual({ podium: [], others: [] });
  });

  it('clears stale results before subscribing to a different room', () => {
    store.connect(messages$, 'tv');
    messages$.next(welcome([score('old-room', 30)]));
    const nextRoom$ = new Subject<GameServerMessage>();

    store.connect(nextRoom$, 'tv');
    expect(store.vm()).toEqual({ podium: [], others: [] });
    expect(messages$.observed).toBe(false);

    messages$.next(welcome([score('stale', 99)]));
    expect(podiumIds(store)).toEqual([]);
    nextRoom$.next(welcome([score('new-room', 10)]));
    expect(podiumIds(store)).toEqual(['new-room']);
  });

  it('ranks teams by score and splits the podium from the remaining teams', () => {
    store.connect(messages$, 'tv');

    messages$.next(
      welcome([score('four', 12), score('one', 90), score('three', 40), score('two', 60)]),
    );

    expect(store.vm()).toEqual({
      podium: [
        { ...score('one', 90), place: 1 },
        { ...score('two', 60), place: 2 },
        { ...score('three', 40), place: 3 },
      ],
      others: [{ ...score('four', 12), place: 4 }],
    });
  });

  it('keeps the server order for equal scores', () => {
    store.connect(messages$, 'tv');

    messages$.next(welcome([score('four', 22), score('one', 22), score('three', 22)]));

    expect(podiumIds(store)).toEqual(['four', 'one', 'three']);
  });
});
