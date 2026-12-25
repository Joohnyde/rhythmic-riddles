import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { Router } from '@angular/router';
import { GameSession } from '../../../core/session/game-session.service';
import { WinnerStore } from '../../../domain/game/state/winner.store';
import { WinnerSceneComponent } from '../../../shared/ui/winner-scene/winner-scene.component';

@Component({
  selector: 'rr-admin-winner-page',
  imports: [WinnerSceneComponent],
  templateUrl: './admin-winner.page.html',
  styleUrl: './admin-winner.page.scss',
})
export class AdminWinnerPage implements OnInit, OnDestroy {
  readonly session = inject(GameSession);
  readonly store = inject(WinnerStore);
  private readonly router = inject(Router);

  ngOnInit(): void {
    if (!this.session.code || !this.session.messages$) {
      void this.router.navigate(['admin']);
      return;
    }
    this.store.connect(this.session.messages$, 'admin');
  }

  ngOnDestroy(): void {
    this.store.disconnect();
  }
}
