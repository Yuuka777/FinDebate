<template>
  <section class="panel pending">
    <div class="section-head">
      <span class="section-title">{{ title }}</span>
      <span class="pending-badge">PENDING</span>
    </div>
    <div class="pending-surface area" :style="{ minHeight: height }" aria-hidden="true"></div>
  </section>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  height: { type: String, default: '120px' }
})
</script>

<style scoped>
.area {
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
}
</style>
