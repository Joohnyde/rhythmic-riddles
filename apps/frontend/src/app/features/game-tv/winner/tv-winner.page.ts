import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { Router } from '@angular/router';
import { GameSession } from '../../../core/session/game-session.service';
import { WinnerStore } from '../../../domain/game/state/winner.store';
import { WinnerSceneComponent } from '../../../shared/ui/winner-scene/winner-scene.component';

@Component({
  selector: 'rr-tv-winner-page',
  imports: [WinnerSceneComponent],
  templateUrl: './tv-winner.page.html',
  styleUrl: './tv-winner.page.scss',
})
export class TvWinnerPage implements OnInit, OnDestroy {
  readonly session = inject(GameSession);
  readonly store = inject(WinnerStore);
  private readonly router = inject(Router);

  ngOnInit(): void {
    if (!this.session.code || !this.session.messages$) {
      void this.router.navigate(['']);
      return;
    }
    this.store.connect(this.session.messages$, 'tv');
  }

  ngOnDestroy(): void {
    this.store.disconnect();
  }
}
