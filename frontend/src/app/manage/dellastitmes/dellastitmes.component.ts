import {ChangeDetectionStrategy, Component, OnInit} from '@angular/core';
import {DatePipe, formatDate} from '@angular/common';
import Swal from 'sweetalert2';
import {DiscounterService, LastRun} from '../../service/server/discounter.service';

/**
 * Löschen der Angebote des letzten Sammel-Laufs – je Discounter einzeln.
 * Gelöscht werden nur Angebote, die in diesem Lauf gespeichert wurden.
 */
@Component({
  selector: 'app-dellastitmes',
  // Angular 22 nutzt standardmäßig OnPush; der bestehende Code setzt auf die bisherige Prüfung
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [DatePipe],
  templateUrl: './dellastitmes.component.html',
  styleUrls: ['./dellastitmes.component.css'],
})
export class DellastitmesComponent implements OnInit {
  runs: LastRun[] = [];
  loading = false;
  busy: string | null = null;
  message = '';
  error = '';

  constructor(private discService: DiscounterService) {
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.discService.getLastRuns().subscribe({
      next: runs => {
        this.runs = runs;
        this.loading = false;
      },
      error: err => {
        this.error = 'Übersicht konnte nicht geladen werden: ' + (err?.message ?? err);
        this.loading = false;
      }
    });
  }

  async delete(run: LastRun): Promise<void> {
    const answer = await Swal.fire({
      title: `${run.discounter}: letzten Lauf löschen?`,
      text: `${run.deletable} Angebote aus dem Lauf vom ${run.startedAt ? formatDate(run.startedAt, 'dd.MM.yyyy HH:mm', 'en-US') : ''} werden endgültig gelöscht.`,
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Löschen',
      cancelButtonText: 'Abbrechen',
      confirmButtonColor: '#b71c1c',
    });
    if (!answer.isConfirmed) {
      return;
    }
    this.busy = run.discounter;
    this.message = '';
    this.error = '';
    this.discService.deleteLastRun(run.discounter).subscribe({
      next: res => {
        this.message = res.message;
        this.busy = null;
        this.load();
      },
      error: err => {
        this.error = 'Löschen fehlgeschlagen: ' + (err?.error?.message ?? err?.message ?? err);
        this.busy = null;
      }
    });
  }
}
