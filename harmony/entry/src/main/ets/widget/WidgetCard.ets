let storage = new LocalStorage();

@Entry(storage)
@Component
struct WidgetCard {
  @LocalStorageProp('title') title: string = '晚钟';
  @LocalStorageProp('bedtime') bedtime: string = '21:30';
  @LocalStorageProp('countdown') countdown: string = '';
  @LocalStorageProp('nextTitle') nextTitle: string = '';
  @LocalStorageProp('acked') acked: boolean = false;
  @LocalStorageProp('streak') streak: string = '';
  @LocalStorageProp('lightsOut') lightsOut: string = '';
  @LocalStorageProp('openHint') openHint: string = '';

  build() {
    Column({ space: 4 }) {
      Row() {
        Text(this.title)
          .fontSize(10)
          .fontColor('#A9A5CC')
        Text(this.streak)
          .fontSize(9)
          .fontColor('#6E6A93')
      }
      .width('100%')
      .justifyContent(FlexAlign.SpaceBetween)

      Row() {
        Text(this.bedtime)
          .fontSize(30)
          .fontWeight(FontWeight.Bold)
          .fontColor('#F5F3FF')
        Text(this.lightsOut)
          .fontSize(8)
          .letterSpacing(1)
          .fontColor('#6E6A93')
          .margin({ left: 5, bottom: 5 })
      }
      .width('100%')
      .alignItems(VerticalAlign.Bottom)

      Text(this.countdown)
        .fontSize(10)
        .fontColor(this.acked ? '#69E6B1' : '#F7E8C2')
        .maxLines(1)
      Text(this.nextTitle)
        .fontSize(12)
        .fontColor('#F5F3FF')
        .maxLines(1)
      Text(this.openHint)
        .fontSize(8)
        .fontColor('#6E6A93')
        .maxLines(1)
    }
    .width('100%')
    .height('100%')
    .padding(12)
    .alignItems(HorizontalAlign.Start)
    .borderRadius(20)
    .linearGradient({
      angle: 180,
      colors: [['#141830', 0.0], ['#0B0E1E', 0.6], ['#080A14', 1.0]]
    })
    .border({ width: 1, color: '#26FFFFFF' })
    .onClick((): void => {
      postCardAction(this, {
        action: 'router',
        abilityName: 'EntryAbility',
        params: { 'from': 'card' }
      });
    })
  }
}
