<template>
  <div class="preview">
    <h1>preview</h1>
    <p v-if="!isTableEmpty">Do you want to use this source?</p>
<!--    todo: could indicate a more accurate error -->
    <p v-if="isTableEmpty">The link was incorrect or the source could not be parsed.</p>
    <button @click="clickConfirm" class="imgbutton" :disabled="isTableEmpty">
      <img v-if="primaryColor !== 'light'" class="image" src="../icons/confirmdark.png" alt="OK"/>
      <img v-if="primaryColor === 'light'" class="image" src="../icons/confirmlight.png" alt="OK"/>
    </button>
    <button @click="clickCancel" class="imgbutton">
      <img v-if="primaryColor !== 'light'" class="image" src="../icons/crossdark.png" alt="X"/>
      <img v-if="primaryColor === 'light'" class="image" src="../icons/crosslight.png" alt="X"/>
    </button>
  </div>
</template>

<script setup lang="ts">
import {computed} from "vue";
import {useMainStore} from "@/store/mainStore.ts";
import axios from "axios";

const store = useMainStore();
const tableData = computed(() => store.tableData);
const primaryColor = computed(() => store.primaryColor);
const sourceTab = computed(() => store.sourceTab);
const selectedArtist = computed(() => store.selectedArtist);

const isTableEmpty = computed(() => tableData.value.length === 0);

const clickCancel = () => {
  axios
      .post("/api/cleanArtistSource", null, {
        params: {
          source: sourceTab.value,
          artist: selectedArtist.value,
        },
      })
      .catch((error) => {
        console.error(error);
      });
  store.setPreviewVis(false);
};

const clickConfirm = () => {
  axios
      .post("/api/confirmSaveUrl", null, {
        params: {
          source: sourceTab.value,
          artist: selectedArtist.value,
        },
      })
      .catch((error) => {
        console.error(error);
      });
  store.setPreviewVis(false);
};
</script>

<style scoped>
.preview {
  width: 100%;
  height: 100%;
  background-color: var(--subtle-color);
  font-size: 15px;
}

h1 {
  font-size: 18px;
  color: var(--accent-color);
}

p,
h1 {
  position: relative;
  left: 6px;
}

button {
  margin-left: 8px;
  border: none;
  border-radius: 5px;
  width: 60px;
}

.imgbutton,
.image {
  margin-left: 22px;
  height: 26px;
  width: 26px;
  padding: 0;
  background-color: transparent;
}

.imgbutton:hover {
  opacity: 50%;
}

:disabled {
  opacity: 0.15;
  pointer-events: none;
}
</style>
