import { Routes } from '@angular/router';
import { GridComponent } from './grid/grid.component';
import { UppercaseComponent } from './uppercase/uppercase.component';
import { ChatRoomComponent } from './chat/chatroom.component';
import {OnOffStreamComponent} from "./onoffstream/on-off-stream.component";
import { TaskCommandComponent } from './task-command/task-command.component';

export const routes: Routes = [
  { path: '', component: GridComponent },
  { path: 'uppercase', component: UppercaseComponent },
  { path: 'asterix', component: ChatRoomComponent, data: { room: 'Asterix' } },
  { path: 'obelix', component: ChatRoomComponent, data: { room: 'Obelix' } },
  { path: 'onoffstream', component: OnOffStreamComponent },
  { path: 'task-command', component: TaskCommandComponent },
  { path: '**', redirectTo: '' },
];
