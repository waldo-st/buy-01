import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { FilesizePipe } from '../../../../pipes/filesize.pipe';
import { TruncatePipe } from '../../../../pipes/truncate.pipe';

@Component({
  selector: 'app-media',
  standalone: true,
  imports: [
    CommonModule, 
    FormsModule,
    DatePipe,
    TruncatePipe,
    FilesizePipe
  ],
  templateUrl: './media.component.html',
  styleUrls: ['./media.component.scss']
})
export class MediaComponent {
  viewMode: 'grid' | 'list' = 'grid';
  isDragging = false;
  selectedItems: any[] = [];
  currentPage = 1;
  totalPages = 1;
  mediaItems = [
    {
      id: 1,
      name: 'image1.jpg',
      type: 'image',
      url: 'https://via.placeholder.com/300',
      size: 1024 * 1024 * 2.5, // 2.5MB
      date: new Date()
    },
    {
      id: 2,
      name: 'document.pdf',
      type: 'document',
      url: '',
      size: 1024 * 250, // 250KB
      date: new Date()
    }
  ];

  openUploadDialog() {
    console.log('Open upload dialog');
    // Implémentez la logique d'upload ici
  }

  onFileDrop(event: DragEvent) {
    event.preventDefault();
    this.isDragging = false;
    const files = event.dataTransfer?.files;
    if (files) {
      console.log('Files dropped:', files);
    }
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    this.isDragging = true;
  }

  toggleSelect(id: number) {
    const index = this.selectedItems.indexOf(id);
    if (index > -1) {
      this.selectedItems.splice(index, 1);
    } else {
      this.selectedItems.push(id);
    }
  }

  isSelected(id: number): boolean {
    return this.selectedItems.includes(id);
  }
}