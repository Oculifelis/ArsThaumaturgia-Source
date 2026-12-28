// Test script only, never in the jar. Copy it to kubejs/server_scripts of a test server that has KubeJS and Rhino.
// Every line in logs/kubejs/server.log that starts with ATKJS has to say PASS.
ServerEvents.recipes(event => {
  event.remove({ id: 'ars_thaumaturgia:summon_ritual/taint' })
  event.custom({
    type: 'thaumaturge:infusion',
    catalyst: { item: 'minecraft:stick' },
    components: [{ item: 'minecraft:flint' }, { item: 'ars_nouveau:source_gem' }],
    aspects: [{ aspect: 'thaumaturge:motus', amount: 5 }],
    instability: 1,
    result: { id: 'minecraft:arrow', count: 8 }
  }).id('kubejs:at_arrows')
})

ServerEvents.tags('item', event => {
  event.add('ars_thaumaturgia:boss_drops/archwood_serpent', 'ars_thaumaturgia:oathbound_spear')
})

ServerEvents.generateData('last', event => {
  const table = 'ars_thaumaturgia:ars_thaumaturgia/'
  event.json(table + 'infusion_source/source_maul', { recipe: 'ars_thaumaturgia:infusion/source_maul', source: 1234 })
  event.json(table + 'infusion_source/at_arrows', { recipe: 'kubejs:at_arrows', source: 77 })
  event.json(table + 'runebound_golem/fight', { draw_ticks: 90 })
  event.json('ars_thaumaturgia:unwritten_hierophant/defaults', { pages: { count: 6 } })
})

ServerEvents.loaded(event => {
  const Id = Java.loadClass('net.minecraft.resources.ResourceLocation')
  const Tables = Java.loadClass('com.arsthaumaturgia.data.ATDataTables')
  const Golem = Java.loadClass('com.arsthaumaturgia.boss.golem.GolemFight')
  const Giant = Java.loadClass('com.arsthaumaturgia.boss.giant.InkGiantRules')
  const recipes = event.server.recipeManager
  const check = (what, got, want) => console.info(`ATKJS ${String(got) === String(want) ? 'PASS' : 'FAIL'} ${what}: ${got}, wanted ${want}`)
  const cost = id => Tables.infusionSourceCost(Id.parse(id))
  check('recipe removed', recipes.byKey(Id.parse('ars_thaumaturgia:summon_ritual/taint')).isPresent(), false)
  check('infusion added', recipes.byKey(Id.parse('kubejs:at_arrows')).isPresent(), true)
  check('Source cost changed', cost('ars_thaumaturgia:infusion/source_maul'), 1234)
  check('Source cost on a script infusion', cost('kubejs:at_arrows'), 77)
  check('other Source cost kept', cost('ars_thaumaturgia:infusion/fourfold_glaive'), 6500)
  check('golem draw_ticks changed', Golem.get().drawTicks(), 90)
  check('golem aim_ticks kept', Golem.get().aimTicks(), 20)
  check('giant page count changed', Giant.get().pages().count(), 6)
  check('giant page damage kept', Giant.get().pages().damage(), 4)
  check('drop tag extended', Item.of('ars_thaumaturgia:oathbound_spear').hasTag('ars_thaumaturgia:boss_drops/archwood_serpent'), true)
  check('drop tag kept', Item.of('ars_thaumaturgia:wildroot_bow').hasTag('ars_thaumaturgia:boss_drops/archwood_serpent'), true)
})
