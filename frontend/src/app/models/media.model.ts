export interface Media {
  id: string;
  imagePath: string;
  productId: string;
}

export interface ImagePreview {
  file: File;
  isExisting: boolean;
  url: string;
}