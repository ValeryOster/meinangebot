import {Injectable} from '@angular/core';
import {HttpClient} from "@angular/common/http";
import {Observable} from "rxjs";
import {environment} from "../../../environments/environment";

export class Discounter {
  id: number;
  gatherDate: string;
  /** Ergebnis je Discounter, z. B. {"Penny": "120 neue Angebote", "Netto": "FEHLER: ..."} */
  discount: { [name: string]: string };
  duration: number;
  expiryDate: string;
}

export interface GatherStartResponse {
  started: boolean;
  message: string;
  skipped?: string[];
}

export interface GatherStatus {
  running: boolean;
  current: string | null;
  startedAt: string | null;
  available: string[];
}

/** Letzter Sammel-Lauf eines Discounters (GET /manage/lastruns). */
export interface LastRun {
  discounter: string;
  /** aktuell gültige Angebote (bis heute oder später) */
  current: number;
  startedAt?: string;
  finishedAt?: string;
  result?: string;
  /** Angebote, die im letzten Lauf gespeichert wurden und noch vorhanden sind */
  deletable: number;
  deletedAt?: string;
  deleted?: number;
}

export interface DeleteRunResponse {
  discounter: string;
  deleted: number;
  message: string;
}

@Injectable({
  providedIn: 'root'
})
export class DiscounterService {

  private url = environment.apiUrl+'/manage/';

  constructor(private http: HttpClient) {
  }

  getAll(): Observable<Discounter[]> {
    let url = this.url + 'start';

    return this.http.get<Discounter[]>(url)
  }

  startGather(discounters: string[]): Observable<GatherStartResponse> {
    return this.http.post<GatherStartResponse>(this.url + 'gather', discounters);
  }

  getStatus(): Observable<GatherStatus> {
    return this.http.get<GatherStatus>(this.url + 'status');
  }

  getLastRuns(): Observable<LastRun[]> {
    return this.http.get<LastRun[]>(this.url + 'lastruns');
  }

  deleteLastRun(discounter: string): Observable<DeleteRunResponse> {
    return this.http.post<DeleteRunResponse>(this.url + 'lastruns/' + encodeURIComponent(discounter) + '/delete', null);
  }
}
