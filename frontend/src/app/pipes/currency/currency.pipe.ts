import { Pipe, PipeTransform } from '@angular/core';

@Pipe({
  name: 'currency',
  standalone: true
})
export class CurrencyPipe implements PipeTransform {

  transform(value: number | null | undefined, unite: string = 'Fcfa'): string {
    if (value == null) return `0 ${unite}`;

    const hasDecimal = value % 1 !== 0;

    const formatted = value.toLocaleString('fr-FR', {
      minimumFractionDigits: hasDecimal ? 1 : 0,
      maximumFractionDigits: hasDecimal ? 2 : 0,
    });

    return `${formatted} ${unite}`;
  }

}
